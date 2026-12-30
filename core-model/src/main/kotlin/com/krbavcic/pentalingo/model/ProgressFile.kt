package com.krbavcic.pentalingo.model

import kotlin.math.max
import kotlin.math.min
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A learner's progress as a file of its own, to keep as a copy or to take to another device.
 *
 * Readable JSON: a header that says what it is, and [Progress] as the app itself keeps it. It
 * holds nothing about the learner but what they have learned. The learner says where it goes, and
 * brings it back; the app never sends it anywhere.
 */
@Serializable
data class ProgressFile(
    /** Always [APP]: another app's JSON is not taken for progress. */
    val app: String,
    /** Raised when an older version could no longer read the file rightly. */
    val format: Int,
    /** The version of Per Ankh that saved it. */
    val version: String,
    /** When it was saved, in epoch milliseconds. */
    val saved: Long,
    val progress: Progress,
) {
    fun encode(): String = JSON.encodeToString(serializer(), this)

    /** What a file turned out to be. */
    sealed interface Read {
        data class Found(val file: ProgressFile) : Read

        /** Saved by a later version of Per Ankh, in a format this one does not know. */
        data object TooNew : Read

        /** Some other file, or a damaged one. */
        data object NotProgress : Read
    }

    companion object {
        const val APP = "perankh"
        const val FORMAT = 1

        /** Far more than the whole course can take up; a larger file is something else. */
        const val MAX_BYTES = 8 * 1024 * 1024

        private val JSON = Json { ignoreUnknownKeys = true }

        fun of(progress: Progress, version: String, saved: Long) = ProgressFile(APP, FORMAT, version, saved, progress)

        fun read(text: String): Read = try {
            // The header first: a later format may not fit the rest.
            val header = JSON.decodeFromString(Header.serializer(), text)
            when {
                header.app != APP || header.format < 1 -> Read.NotProgress
                header.format > FORMAT -> Read.TooNew
                else -> Read.Found(JSON.decodeFromString(serializer(), text))
            }
        } catch (e: SerializationException) {
            Read.NotProgress
        } catch (e: IllegalArgumentException) {
            Read.NotProgress
        }
    }

    @Serializable
    private data class Header(val app: String, val format: Int)
}

/**
 * This progress and [other] as one, for a learner who has studied on two devices or brings back a
 * saved copy. Nothing learned on either side is lost, and neither the order nor doing it twice
 * changes the result.
 *
 * Of an item both know, the later review counts: it is the better measure of what is remembered
 * now. What never goes backwards (lessons, awards, texts, days) is joined. Totals are not added
 * up, because the two may share a past, and adding would count it twice: the larger is kept.
 */
fun Progress.mergedWith(other: Progress): Progress {
    // Right and nearly right answers only mean something beside the answers they are part of.
    val totals = maxOf(
        this, other,
        compareBy<Progress> { it.answered }.thenBy { it.correct }.thenBy { it.nearlyRight },
    )
    return Progress(
        memories = memories.join(other.memories, ::laterOf),
        lessons = lessons.join(other.lessons) { a, b ->
            LessonRecord(
                completions = max(a.completions, b.completions),
                bestAccuracy = max(a.bestAccuracy, b.bestAccuracy),
                firstCompleted = min(a.firstCompleted, b.firstCompleted),
                lastCompleted = max(a.lastCompleted, b.lastCompleted),
            )
        },
        awards = awards.join(other.awards, ::minOf),
        studyDays = studyDays + other.studyDays,
        confusions = confusions.join(other.confusions, ::maxOf),
        counters = counters.join(other.counters, ::maxOf),
        textsRead = textsRead + other.textsRead,
        revealed = revealed + other.revealed,
        answered = totals.answered,
        correct = totals.correct,
        nearlyRight = totals.nearlyRight,
        secondsStudied = max(secondsStudied, other.secondsStudied),
    )
}

private fun laterOf(a: Memory, b: Memory): Memory {
    val later = maxOf(
        a, b,
        // The stability settles two reviews in the same instant, so that the order never matters.
        compareBy<Memory> { it.lastReview }.thenBy { it.stability }.thenBy { it.difficulty }.thenBy { it.reps }.thenBy { it.lapses },
    )
    return later.copy(
        firstSeen = min(a.firstSeen, b.firstSeen),
        bestTier = max(a.bestTier, b.bestTier),
        everLapsed = a.everLapsed || b.everLapsed,
    )
}

private fun <V> Map<String, V>.join(other: Map<String, V>, both: (V, V) -> V): Map<String, V> {
    val joined = toMutableMap()
    for ((key, value) in other) joined[key] = joined[key]?.let { both(it, value) } ?: value
    return joined
}
