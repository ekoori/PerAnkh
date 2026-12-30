package com.krbavcic.pentalingo.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseCheckTest {

    private val pages = "https://github.com/ekoori/PerAnkh/releases"
    private val github = "https://api.github.com/repos/ekoori/PerAnkh/releases/latest"
    private val server = "https://perankh.hrana.app/v1/latest"
    private val all = "https://api.github.com/repos/ekoori/PerAnkh/releases?per_page=10"

    private fun answer(tag: String = "v0.3.0", url: String = "$pages/tag/$tag", extra: String = "") =
        """{"tag_name": "$tag", "html_url": "$url", "name": "Per Ankh", "assets": [{"name": "PerAnkh.apk"}]$extra}"""

    @Test
    fun `GitHub's answer gives the version and its page`() {
        assertEquals(Release("0.3.0", "$pages/tag/v0.3.0"), parseRelease(answer(), pages))
    }

    @Test
    fun `drafts, pre-releases, other projects and nonsense do not count`() {
        assertNull(parseRelease(answer(extra = """, "draft": true"""), pages))
        assertNull(parseRelease(answer(extra = """, "prerelease": true"""), pages))
        assertNull(parseRelease(answer(url = "https://github.com/someone/else/releases/tag/v9.0.0"), pages))
        assertNull(parseRelease(answer(url = "https://example.com/PerAnkh.apk"), pages))
        assertNull(parseRelease(answer(tag = "latest"), pages))
        assertNull(parseRelease("""{"tag_name": {}, "html_url": 3}""", pages))
        assertNull(parseRelease("<html>rate limited</html>", pages))
        assertNull(parseRelease("[]", pages))
    }

    @Test
    fun `the server is asked only when GitHub cannot answer`() = runBlocking {
        val asked = mutableListOf<String>()
        fun releases(replies: Map<String, String?>) = ReleaseCheck(listOf(github, server), all, pages) { url ->
            asked += url
            replies[url]
        }

        assertEquals("0.3.0", releases(mapOf(github to answer(), server to answer("v0.2.0"))).latest("0.3.0")?.public?.version)
        assertEquals(listOf(github), asked)

        asked.clear()
        assertEquals("0.2.0", releases(mapOf(github to null, server to answer("v0.2.0"))).latest("0.2.0")?.public?.version)
        assertEquals(listOf(github, server), asked)

        // An answer that does not hold up is as good as none.
        assertEquals("0.2.0", releases(mapOf(github to "{}", server to answer("v0.2.0"))).latest("0.2.0")?.public?.version)
        assertNull(releases(mapOf(github to null, server to null)).latest("0.2.0"))
    }

    @Test
    fun `only someone on a test version is told of test versions`() = runBlocking {
        val asked = mutableListOf<String>()
        val test = """, "prerelease": true"""
        val list = "[${answer("v1.1.2", extra = test)}, ${answer("v1.1.10", extra = test)}, " +
            "${answer("v1.2.0", extra = """, "draft": true""")}, ${answer("v1.0.0")}]"
        fun check(replies: Map<String, String?>) = ReleaseCheck(listOf(github, server), all, pages) { url ->
            asked += url
            replies[url]
        }
        val out = check(mapOf(github to answer("v1.0.0"), all to list))

        // On the public version, or one before it: the list is not even asked for.
        for (installed in listOf("0.8.0", "1.0.0")) {
            asked.clear()
            val latest = out.latest(installed)!!
            assertEquals(listOf(github), asked)
            assertNull(latest.test)
            assertEquals("1.0.0".takeIf { it != installed }, latest.update(installed)?.version)
        }

        // On a test version: the newest of them, by number and not by its place in the list.
        val latest = out.latest("1.1.2")!!
        assertTrue(latest.isTest("1.1.2"))
        assertEquals("1.1.10", latest.update("1.1.2")?.version)
        assertNull(latest.update("1.1.10"))

        // Without the list, a test version is still known for what it is, and offered nothing.
        val alone = check(mapOf(github to answer("v1.0.0"), all to "rate limited")).latest("1.1.2")!!
        assertTrue(alone.isTest("1.1.2"))
        assertNull(alone.update("1.1.2"))

        // Once a later version is public, a test version moves on to it.
        assertEquals("1.1.3", Latest(Release("1.1.3", pages), null).update("1.1.2")?.version)
    }

    @Test
    fun `versions compare as numbers, pre-releases before their release`() {
        val ordered = listOf("0.2.0", "0.3.0-beta.2", "0.3.0-beta.10", "0.3.0", "0.10.0", "1.0.0")
        for (i in ordered.indices) {
            for (j in ordered.indices) {
                val order = compareVersions(ordered[i], ordered[j])
                assertTrue("${ordered[i]} vs ${ordered[j]}: $order", Integer.signum(order) == Integer.signum(i.compareTo(j)))
            }
        }
    }
}
