package com.krbavcic.pentalingo.engine

import com.krbavcic.pentalingo.model.Pos
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.script.Translit
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseFactoryTest {

    private val course = Fixture.course

    private fun factory(seed: Long = 1, vararg extra: WordItem): ExerciseFactory {
        val c = course.copy(items = course.items + extra)
        return ExerciseFactory(c, Knowledge(c, Progress(), 0), Random(seed))
    }

    private fun word(id: String) = course[id] as WordItem

    private fun isH(c: Char) = Translit.family(c) == 'h'

    @Test
    fun `picking the right h in a word counts towards the h family`() {
        for (seed in 1L..20L) {
            val ex = factory(seed).build(word("w:ptH"), ExerciseKind.TRANSLITERATE, hard = false) as Arrange
            val hs = ex.tiles.map { it.face.single() }.filter(::isH).distinct()
            assertEquals("tiles ${ex.tiles.map { it.face }}", hs.size > 1, ExerciseFactory.TALLY_H_FAMILY in ex.tallies)
        }
        val without = factory().build(word("w:nfr"), ExerciseKind.TRANSLITERATE, hard = false) as Arrange
        assertFalse(ExerciseFactory.TALLY_H_FAMILY in without.tallies)
    }

    @Test
    fun `sounding out a word counts towards the h family when another h was on offer`() {
        val counted = (1L..40L).map { seed ->
            val ex = factory(seed).soundOut(word("w:Hna"))!!
            val answer = ex.choices[ex.correct].translit!!
            val offered = ex.choices.map { it.translit!! }.any { it.length == answer.length && it != answer && isH(it[0]) && it[0] != 'ḥ' }
            assertEquals("${ex.choices.map { it.translit }}", offered, ExerciseFactory.TALLY_H_FAMILY in ex.tallies)
            offered
        }
        assertTrue("never another h", counted.any { it })
        assertTrue("always another h", counted.any { !it })
    }

    @Test
    fun `tiles laid right bump the tally, laid wrong they do not`() {
        fun tally(right: Boolean): Int {
            var now = 1_760_000_000_000L
            var p = Progress()
            var counted = 0
            for (lesson in course.lessons) for (sitting in 1..5) {
                if (p.isCompleted(lesson.id)) break
                val s = Session.forLesson(course, p, lesson, now, seed = sitting * 31L, clock = { now })
                while (true) {
                    val ex = s.advance() ?: break
                    val wrong = !right && ex is Arrange && ExerciseFactory.TALLY_H_FAMILY in ex.tallies
                    if (ex is Arrange && ExerciseFactory.TALLY_H_FAMILY in ex.tallies) counted++
                    // The h-family signs are answered wrong too, so only the tiles are measured.
                    val sign = ex is MultipleChoice && ExerciseFactory.TALLY_H_FAMILY in ex.tallies
                    s.submit(
                        when {
                            sign -> Answer.Pick(((ex as MultipleChoice).correct + 1) % ex.choices.size)
                            wrong -> Answer.Tiles(listOf("b"))
                            else -> ex.solution()
                        },
                    )
                }
                p = Recording.apply(course, p, s.result()).progress
                now += 86_400_000L
            }
            assertTrue("no tiles with another h came up", counted > 0)
            return p.counters[ExerciseFactory.TALLY_H_FAMILY] ?: 0
        }
        assertTrue(tally(right = true) > 0)
        assertEquals(0, tally(right = false))
    }

    @Test
    fun `a word to transliterate has every letter written, but for a weak j`() {
        fun asked(w: WordItem) = factory(1, w).build(w, ExerciseKind.TRANSLITERATE, hard = false)
        assertNull("the second r is not written", asked(WordItem("w:prr", "prr", "Q3:D21", "to go out", Pos.VERB)))
        assertNotNull("a weak verb's last j", asked(WordItem("w:jrj", "jrj", "M17-D21", "to do", Pos.VERB)))
        val ptah = word("w:ptH")
        assertNotNull(asked(ptah))
        assertNull(asked(ptah.copy(id = "w:odd", irregular = true)))
    }

    @Test
    fun `a pronoun that shares its English says which one it is`() {
        val man = WordItem("w:pt1", "pt", "Q3:X1", "you", Pos.PRONOUN, note = "To a man.")
        val woman = WordItem("w:pn1", "pn", "Q3:N35", "you", Pos.PRONOUN, note = "To a woman.")
        val he = WordItem("w:pf1", "pf", "Q3:I9", "he", Pos.PRONOUN, note = "Only one of these.")
        val f = factory(1, man, woman, he)
        assertTrue(f.wordExplanation(man).endsWith("To a man."))
        assertTrue(f.wordExplanation(woman).endsWith("To a woman."))
        assertFalse("nothing to tell it from", he.note!! in f.wordExplanation(he))
    }
}
