package com.krbavcic.pentalingo.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A published release: its version, and its page, where the APK and the release notes are. */
data class Release(val version: String, val url: String)

/**
 * What is out: the newest [public] release and, for someone who has a test version installed, the
 * newest [test] version. Test versions are GitHub's pre-releases: they come out before the public
 * version and carry a higher number, so a version above the public one is a test version.
 */
data class Latest(val public: Release, val test: Release? = null) {
    /** Whether [installed] is a test version. */
    fun isTest(installed: String): Boolean = compareVersions(installed, public.version) > 0

    /** The version to install over [installed], or null if there is none newer to offer. */
    fun update(installed: String): Release? = listOfNotNull(public, test)
        .filter { compareVersions(it.version, installed) > 0 }
        .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
}

/**
 * Finds the newest release, for the About page.
 *
 * Asks each source in turn, GitHub's release API first and then the Per Ankh server, which answers
 * in GitHub's own shape from its copy of the same release, for networks where GitHub cannot be
 * reached. The question carries nothing but the app's name and version, as its User-Agent. An
 * answer counts only if it is a full release whose page is under [pages], so neither source can
 * send anyone elsewhere. See PRIVACY.md, "Checking for a new version".
 *
 * Test versions are looked up only for someone who has one: nobody else is told of them.
 *
 * @param testSource GitHub's list of releases, test versions included.
 * @param fetch reads a URL, giving its body or null; tests stand in for the network with it.
 */
class ReleaseCheck(
    private val sources: List<String>,
    private val testSource: String,
    private val pages: String,
    private val fetch: (String) -> String?,
) {
    constructor(sources: List<String>, testSource: String, pages: String, userAgent: String) :
        this(sources, testSource, pages, { url -> get(url, userAgent) })

    /** What is out, for someone who has [installed]; null if no source could say. */
    suspend fun latest(installed: String): Latest? = withContext(Dispatchers.IO) {
        val public = sources.firstNotNullOfOrNull { url -> fetch(url)?.let { parseRelease(it, pages) } }
            ?: return@withContext null
        val latest = Latest(public)
        if (!latest.isTest(installed)) latest
        else latest.copy(test = fetch(testSource)?.let { newestOfAll(it, pages) })
    }
}

private val VERSION = Regex("""\d+\.\d+\.\d+(-[0-9A-Za-z.]+)?""")

/** The release in a GitHub API answer, or null if it is not a full release published under [pages]. */
internal fun parseRelease(body: String, pages: String): Release? = try {
    release(Json.parseToJsonElement(body), pages, tests = false)
} catch (e: IllegalArgumentException) {
    // Not JSON, or not shaped like a release.
    null
}

/** The newest version in GitHub's list of releases, test versions included; null if it has none. */
internal fun newestOfAll(body: String, pages: String): Release? = try {
    Json.parseToJsonElement(body).jsonArray
        .mapNotNull { release(it, pages, tests = true) }
        .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
} catch (e: IllegalArgumentException) {
    null
}

/** One release as GitHub describes it, if it is published under [pages] and, unless [tests], not a test version. */
private fun release(element: JsonElement, pages: String, tests: Boolean): Release? {
    val json = element.jsonObject
    fun text(key: String) = json[key]?.jsonPrimitive?.contentOrNull
    fun flag(key: String) = json[key]?.jsonPrimitive?.booleanOrNull == true
    val version = text("tag_name")?.removePrefix("v")
    val url = text("html_url")
    return when {
        version == null || url == null || flag("draft") || (flag("prerelease") && !tests) -> null
        !VERSION.matches(version) || !url.startsWith("$pages/") -> null
        else -> Release(version, url)
    }
}

/**
 * Orders versions as semantic versioning does: 0.9.0 < 0.10.0, and pre-releases before their
 * release, 0.3.0-beta.2 < 0.3.0-beta.10 < 0.3.0.
 */
fun compareVersions(a: String, b: String): Int {
    val (coreA, preA) = a.split('-', limit = 2).let { it[0] to it.getOrNull(1) }
    val (coreB, preB) = b.split('-', limit = 2).let { it[0] to it.getOrNull(1) }
    val core = compareIdentifiers(coreA.split('.'), coreB.split('.'))
    return when {
        core != 0 -> core
        preA == preB -> 0
        preA == null -> 1
        preB == null -> -1
        else -> compareIdentifiers(preA.split('.'), preB.split('.'))
    }
}

/** Dot-separated identifiers: numbers by value and before words, words alphabetically. */
private fun compareIdentifiers(a: List<String>, b: List<String>): Int {
    for (i in 0 until minOf(a.size, b.size)) {
        val x = a[i].toIntOrNull()
        val y = b[i].toIntOrNull()
        val order = when {
            x != null && y != null -> x.compareTo(y)
            x != null -> -1
            y != null -> 1
            else -> a[i].compareTo(b[i])
        }
        if (order != 0) return order
    }
    return a.size.compareTo(b.size)
}

/** A URL's body if it answers 200 within a few seconds, else null. */
private fun get(url: String, userAgent: String): String? {
    val connection = try {
        URL(url).openConnection() as HttpURLConnection
    } catch (e: IOException) {
        return null
    }
    return try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.useCaches = false
        // GitHub's API refuses requests that do not name their client.
        connection.setRequestProperty("User-Agent", userAgent)
        connection.setRequestProperty("Accept", "application/vnd.github+json, application/json")
        if (connection.responseCode == 200) connection.inputStream.bufferedReader().use { it.readText() } else null
    } catch (e: IOException) {
        null
    } finally {
        connection.disconnect()
    }
}
