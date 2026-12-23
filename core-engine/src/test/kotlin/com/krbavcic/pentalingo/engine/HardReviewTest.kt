package com.krbavcic.pentalingo.engine

import com.krbavcic.pentalingo.model.Course
import com.krbavcic.pentalingo.model.Memory
import com.krbavcic.pentalingo.model.PhraseItem
import com.krbavcic.pentalingo.model.Pos
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.script.Translit
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardReviewTest {

    private val course = Fixture.course
    private val day = 86_400_000L
    private val now = 1_760_000_000_000L
    private val hard = listOf(ReviewMode.ENGLISH, ReviewMode.TRANSLITERATION)

    /** Everything met, each a little better remembered than the one before; well known if [strong]. */
    private fun learned(of: Course = course, strong: Boolean = false): Progress = Progress(
        memories = of.items.withIndex().associate { (i, item) ->
            item.id to Memory(
                stability = if (strong) 40.0 else 2.0 + i * 0.1, difficulty = 5.0,
                lastReview = now - 3 * day, firstSeen = now - 30 * day, reps = 4, bestTier = if (strong) 4 else 1,
            )
        },
    )

    private fun session(mode: ReviewMode, progress: Progress = learned(), of: Course = course, seed: Long = 1) =
        Session.forHardReview(of, progress, mode, now, seed, clock = { now })

    private fun play(s: Session, answer: (Exercise) -> Answer = { it.solution() }): List<Pair<Exercise, Verdict>> = buildList {
        while (true) {
            val ex = s.advance() ?: break
            add(ex to s.submit(answer(ex)))
            check(size < 100) { "the review never ended" }
        }
    }

    private fun prompt(ex: Exercise): Display = when (ex) {
        is MultipleChoice -> ex.prompt
        is Arrange -> ex.prompt
        is Spell -> ex.prompt
        else -> error("a hard review asked a ${ex.kind}")
    }

    /** What the question shows or plays that its review promised to hold back. */
    private fun given(ex: Exercise, mode: ReviewMode): String? {
        val p = prompt(ex)
        val options = (ex as? MultipleChoice)?.choices.orEmpty()
        val word = course[ex.itemId] as? WordItem
        return when (mode) {
            ReviewMode.ENGLISH -> p.translit ?: p.audio ?: options.firstNotNullOfOrNull { it.translit }
            else -> p.text ?: options.firstNotNullOfOrNull { it.label } ?: word?.gloss?.takeIf { "“$it”" in ex.instruction }
        }
    }

    @Test
    fun `a hard review holds back the other half until it is answered`() {
        for (mode in hard) for (strong in listOf(false, true)) for (seed in 1L..15L) {
            for ((ex, verdict) in play(session(mode, learned(strong = strong), seed = seed)!!)) {
                assertNull("$mode ${ex.kind} ${ex.itemId} gives it away", given(ex, mode))
                assertEquals("${ex.kind} ${ex.itemId}", Outcome.CORRECT, verdict.outcome)
            }
        }
    }

    @Test
    fun `it asks both ways round, and spelling of what is known well`() {
        for (mode in hard) {
            fun asked(strong: Boolean) = (1L..20L).flatMap { play(session(mode, learned(strong = strong), seed = it)!!) }.map { it.first }
            val kinds = (asked(false) + asked(true)).map { it.kind }.toSet()
            val expected = if (mode == ReviewMode.ENGLISH) {
                setOf(
                    ExerciseKind.WORD_TO_MEANING, ExerciseKind.MEANING_TO_WORD, ExerciseKind.SPELL,
                    ExerciseKind.PHRASE_TO_MEANING, ExerciseKind.ARRANGE_TRANSLATION, ExerciseKind.ARRANGE_GLYPHS,
                )
            } else {
                setOf(ExerciseKind.TRANSLITERATE, ExerciseKind.WORD_TO_SOUND, ExerciseKind.SOUND_TO_WORD, ExerciseKind.SPELL)
            }
            assertEquals(expected, kinds)
            assertTrue("spelling a word only just learned", asked(false).none { it.kind == ExerciseKind.SPELL })
        }
    }

    @Test
    fun `sitting after sitting, every learned word comes round`() {
        for (mode in hard) {
            var p = learned()
            val asked = mutableSetOf<String>()
            val all = Knowledge(course, p, now).reviewable(mode).map { it.id }.toSet()
            val sittings = (all.size + 11) / 12
            repeat(sittings) {
                val s = session(mode, p, seed = it + 1L)!!
                asked += play(s).map { (ex, _) -> ex.itemId }
                p = Recording.apply(course, p, s.result()).progress
            }
            assertEquals("$mode in $sittings sittings", all, asked)
            assertEquals(mode == ReviewMode.ENGLISH, all.any { course[it] is PhraseItem })
        }
    }

    @Test
    fun `a miss comes back, easier and still without help`() {
        for (mode in hard) {
            val log = play(session(mode, learned(strong = true), seed = 3)!!) { ex ->
                when (ex) {
                    is MultipleChoice -> Answer.Pick((ex.correct + 1) % ex.choices.size)
                    is Arrange -> Answer.Tiles(listOf("nothing"))
                    else -> Answer.Signs(listOf("G1", "G1"))
                }
            }.map { it.first }
            assertTrue("$mode: nothing came back", log.size > log.map { it.itemId }.toSet().size)
            for (ex in log) assertNull("${ex.kind} ${ex.itemId}", given(ex, mode))
            for ((_, asked) in log.groupBy { it.itemId }) {
                assertTrue("${asked.map { it.kind }}", asked.zipWithNext().all { (a, b) -> b.tier <= a.tier })
            }
        }
    }

    @Test
    fun `there is no hard review until enough is learned`() {
        val words = course.words.map { it.id }
        fun with(n: Int) = learned().let { p -> p.copy(memories = p.memories.filterKeys { it in words.take(n) || it.startsWith("s:") }) }
        for (mode in hard) {
            assertNull(session(mode, with(Session.HARD_REVIEW_MIN - 1)))
            assertNotNull(session(mode, with(Session.HARD_REVIEW_MIN)))
        }
    }

    // ---- questions with two right answers -----------------------------------------------------

    private val man = WordItem("w:pt1", "ptr", "Q3-X1-D21", "you", Pos.PRONOUN)
    private val woman = WordItem("w:pn1", "pnr", "Q3-N35-D21", "you", Pos.PRONOUN)
    private val shrine = WordItem("w:nfr2", "nfr", "N35-I9-D21", "shrine", Pos.NOUN)
    private val fair = WordItem("w:an", "ꜥn", "D36-N35", "fair", Pos.ADJECTIVE, accepts = listOf("good"))
    private val into = WordItem("w:ma", "m-ꜥ", "G17", "from", Pos.PREPOSITION)
    private val odd = course.copy(items = course.items + listOf(man, woman, shrine, fair, into))

    private fun ask(word: WordItem, kind: ExerciseKind, mode: ReviewMode, seed: Long = 1) =
        ExerciseFactory(odd, Knowledge(odd, learned(odd), now), Random(seed)).build(word, kind, hard = true, mode = mode)

    private fun word(id: String) = course[id] as WordItem

    @Test
    fun `a word is spelled only when one spelling can be meant`() {
        assertNull("two words are “you”", ask(man, ExerciseKind.SPELL, ReviewMode.ENGLISH))
        assertNull("“good” is also a meaning of ꜥn", ask(word("w:nfr"), ExerciseKind.SPELL, ReviewMode.ENGLISH))
        assertNotNull(ask(man, ExerciseKind.SPELL, ReviewMode.TRANSLITERATION))
        assertNull("two words are nfr", ask(word("w:nfr"), ExerciseKind.SPELL, ReviewMode.TRANSLITERATION))
        assertNotNull(ask(shrine, ExerciseKind.SPELL, ReviewMode.ENGLISH))
        // Shown both, as in a lesson, there is no doubt.
        assertNotNull(ask(word("w:nfr"), ExerciseKind.SPELL, ReviewMode.MIXED))
    }

    @Test
    fun `signs with two readings are not a word to transliterate without its meaning`() {
        val mr = WordItem("w:mr", "mr", "G17-D21", "to love", Pos.VERB)
        val mrh = WordItem("w:mrH", "mrḥ", "G17-D21", "wax", Pos.NOUN, irregular = true)
        val c = course.copy(items = course.items + mr + mrh)
        fun asked(mode: ReviewMode) = ExerciseFactory(c, Knowledge(c, Progress(), now), Random(1)).build(mr, ExerciseKind.TRANSLITERATE, hard = true, mode = mode)
        assertNotNull(asked(ReviewMode.MIXED))
        assertNull(asked(ReviewMode.TRANSLITERATION))
    }

    @Test
    fun `a twin is never offered as a wrong answer`() {
        for (seed in 1L..60L) {
            fun wrong(word: WordItem, kind: ExerciseKind, mode: ReviewMode): List<WordItem> {
                val ex = ask(word, kind, mode, seed) as MultipleChoice
                return ex.choices.filterIndexed { i, _ -> i != ex.correct }.map { odd[it.itemId!!] as WordItem }
            }
            assertTrue(woman !in wrong(man, ExerciseKind.MEANING_TO_WORD, ReviewMode.ENGLISH))
            assertTrue("ꜥn means “good” too", fair !in wrong(word("w:nfr"), ExerciseKind.MEANING_TO_WORD, ReviewMode.ENGLISH))
            assertTrue(shrine !in wrong(word("w:nfr"), ExerciseKind.SOUND_TO_WORD, ReviewMode.TRANSLITERATION))
            assertTrue("written alike", into !in wrong(word("w:m"), ExerciseKind.WORD_TO_SOUND, ReviewMode.TRANSLITERATION))
            val readings = (ask(word("w:nfr"), ExerciseKind.WORD_TO_SOUND, ReviewMode.TRANSLITERATION, seed) as MultipleChoice).choices
            assertEquals("each reading once", 4, readings.map { Translit.normalize(it.translit!!) }.toSet().size)
        }
    }
}
