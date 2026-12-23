package com.krbavcic.pentalingo.engine

import com.krbavcic.pentalingo.model.Course
import com.krbavcic.pentalingo.model.Item
import com.krbavcic.pentalingo.model.ItemKind
import com.krbavcic.pentalingo.model.Memory
import com.krbavcic.pentalingo.model.MemoryState
import com.krbavcic.pentalingo.model.PhraseItem
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.ReadingText
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.script.Mdc

/** How much of a text the learner could read right now. */
data class Readability(
    val words: Int,
    val readableWords: Int,
    val signs: Int,
    val knownSigns: Int,
) {
    val fraction: Float get() = if (words == 0) 0f else readableWords.toFloat() / words
    val complete: Boolean get() = words > 0 && readableWords == words
}

/**
 * What the learner knows at a moment, derived from [Progress] and the clock.
 *
 * Nothing here is stored: recall decays continuously, so "known" is a question asked of a
 * particular instant, and the same progress record gives different answers tomorrow.
 */
class Knowledge(val course: Course, val progress: Progress, val now: Long) {

    fun memory(itemId: String): Memory? = progress.memories[itemId]

    fun state(itemId: String): MemoryState? = memory(itemId)?.state(now)

    fun recall(itemId: String): Double = memory(itemId)?.retrievability(now) ?: 0.0

    fun isIntroduced(itemId: String): Boolean = progress.isIntroduced(itemId)

    /** Stable for at least [Memory.KNOWN_DAYS], even if a little faded now. */
    fun isKnown(itemId: String): Boolean = (memory(itemId)?.stability ?: 0.0) >= Memory.KNOWN_DAYS

    fun isMastered(itemId: String): Boolean = (memory(itemId)?.stability ?: 0.0) >= Memory.MASTERED_DAYS

    /** Introduced and still likely to be recalled: what "can read" means for a word in a text. */
    fun canRecall(itemId: String): Boolean = isIntroduced(itemId) && recall(itemId) >= READABLE_RECALL

    fun knownCount(kind: ItemKind): Int = course.items.count { it.kind == kind && isKnown(it.id) }

    fun masteredCount(): Int = progress.memories.values.count { it.stability >= Memory.MASTERED_DAYS }

    /**
     * The share of real running text, 0 to 1, made of words that pass [counts] — by default the
     * words known across days. Read off [Course.frequency]: the measure of progress that means
     * something outside the app.
     */
    fun coverage(counts: (String) -> Boolean = ::isKnown): Double =
        course.frequency.entries.sumOf { (id, perTenThousand) -> if (counts(id)) perTenThousand else 0.0 } / 10_000

    /** What [coverage] would be with every word in the course known. */
    val fullCoverage: Double get() = course.frequency.values.sum() / 10_000

    /**
     * Items that need a review, weakest first.
     *
     * Due means recall has dropped below [DUE_RECALL] — the point where a review does the most
     * good. Items still fresh are left alone however few others there are; asking about something
     * the learner certainly remembers is the repetition this course is meant not to do.
     */
    fun due(): List<Item> = progress.memories.entries
        .filter { (_, m) -> m.retrievability(now) < DUE_RECALL }
        .sortedBy { (_, m) -> m.retrievability(now) }
        .mapNotNull { (id, _) -> course[id] }

    /**
     * Everything a review in [mode] can ask, what is remembered least first: a hard review is about
     * words, and in English about sentences too. Asked again the same day it goes on to the next
     * ones, because what was just answered is remembered best.
     */
    fun reviewable(mode: ReviewMode): List<Item> = progress.memories.keys.mapNotNull { course[it] }
        .filter { mode == ReviewMode.MIXED || it is WordItem || (it is PhraseItem && mode == ReviewMode.ENGLISH) }
        .sortedBy { recall(it.id) }

    fun fadingCount(): Int = progress.memories.values.count {
        it.state(now) == MemoryState.FADING
    }

    /** Which words of a line can be read now: all of a line that was learned, or words known from elsewhere. */
    fun readableTokens(phrase: PhraseItem): List<Boolean> {
        val lineLearned = canRecall(phrase.id)
        return phrase.tokens.map { lineLearned || it.wordId?.let(::canRecall) == true }
    }

    /**
     * Whether the library may say what a line says: once the line has been learned, even if it has
     * faded since, or when every word in it can be read. Having read the text is not enough: a text
     * grows, and its later lines are taught, and first read, in later units.
     */
    fun opensLine(phrase: PhraseItem): Boolean = isIntroduced(phrase.id) || readableTokens(phrase).all { it }

    fun readability(text: ReadingText): Readability {
        var words = 0
        var readable = 0
        val codes = linkedSetOf<String>()
        for (lineId in text.lines) {
            val phrase = course[lineId] as? PhraseItem ?: continue
            // A word counts if the line was learned, or if the word itself is known from
            // elsewhere — reading a new text with old words is exactly the skill being built.
            words += phrase.tokens.size
            readable += readableTokens(phrase).count { it }
            for (token in phrase.tokens) codes += Mdc.parse(token.mdc).signs
        }
        val taught = codes.mapNotNull { course.signFor(it) }
        return Readability(
            words = words,
            readableWords = readable,
            signs = taught.size,
            knownSigns = taught.count { canRecall(it.id) },
        )
    }

    companion object {
        /** Reviews are scheduled for when recall falls to this. */
        const val DUE_RECALL = 0.85

        const val READABLE_RECALL = 0.7
    }
}
