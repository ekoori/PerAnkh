package com.krbavcic.pentalingo.engine

import com.krbavcic.pentalingo.model.Lesson
import com.krbavcic.pentalingo.model.Memory
import com.krbavcic.pentalingo.model.Pos
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.WordItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTest {

    private val course = Fixture.course
    private val day = 86_400_000L
    private val t0 = 1_760_000_000_000L

    /** Plays a session to the end; [answer] decides what the learner does. */
    private fun play(session: Session, answer: (Exercise, Int) -> Answer = { ex, _ -> ex.solution() }): List<Pair<Exercise, Verdict>> {
        val log = mutableListOf<Pair<Exercise, Verdict>>()
        var step = 0
        while (true) {
            val ex = session.advance() ?: break
            log += ex to session.submit(answer(ex, step++))
            check(step < 200) { "session never ended" }
        }
        return log
    }

    /** Plays sittings of a lesson until it is complete, a day apart. */
    private fun finish(lessonId: String, start: Progress, at: Long, seed: Long = 7): Pair<Progress, Long> {
        var p = start
        var now = at
        repeat(5) {
            if (p.isCompleted(lessonId)) return p to now
            val s = Session.forLesson(course, p, course.lesson(lessonId)!!, now, seed = seed + it, clock = { now })
            play(s)
            p = Recording.apply(course, p, s.result()).progress
            now += day
        }
        check(p.isCompleted(lessonId)) { "$lessonId never completed" }
        return p to now
    }

    private fun afterLessons(vararg ids: String, at: Long = t0): Progress {
        var p = Progress()
        var now = at
        for (id in ids) {
            val (next, later) = finish(id, p, now)
            p = next
            now = later
        }
        return p
    }

    @Test
    fun `a perfect learner gets every exercise right`() {
        var p = Progress()
        var now = t0
        for (lesson in course.lessons) {
            while (!p.isCompleted(lesson.id)) {
                val s = Session.forLesson(course, p, lesson, now, seed = lesson.id.hashCode().toLong(), clock = { now })
                val log = play(s)
                for ((ex, v) in log) assertEquals("${ex.kind} ${ex.itemId}", Outcome.CORRECT, v.outcome)
                val result = s.result()
                assertTrue(result.completed)
                p = Recording.apply(course, p, result).progress
                now += day
            }
        }
        assertTrue(p.isCompleted("l6"))
        assertTrue("t:demo" in p.textsRead)
    }

    @Test
    fun `a long lesson unfolds over several sittings`() {
        // Lesson 4 teaches ten things; no sitting introduces more than five to learn.
        val first = Session.forLesson(course, Progress(), Fixture.lesson4, t0, seed = 1, clock = { t0 })
        val log = play(first)
        val taught = log.map { it.first }.filterIsInstance<Teach>().map { it.itemId }
        assertTrue(taught.size in 1..6)
        val p = Recording.apply(course, Progress(), first.result()).progress
        assertFalse(p.isCompleted("l4"))
        assertFalse("text read before its lines were all taught", "t:demo" in p.textsRead)
    }

    @Test
    fun `every new item is taught before it is tested`() {
        val s = Session.forLesson(course, Progress(), Fixture.lesson1, t0, seed = 1, clock = { t0 })
        val seen = mutableSetOf<String>()
        for ((ex, _) in play(s)) {
            if (ex is Teach) seen += ex.itemId
            else if (ex.kind != ExerciseKind.PAIRS) {
                assertTrue("${ex.itemId} tested before taught", ex.itemId in seen || ex.itemId !in Fixture.lesson1.teach)
            }
        }
        assertEquals(Fixture.lesson1.teach.take(5).toSet(), seen)
    }

    @Test
    fun `a new item comes back a few steps after it is first tested`() {
        val s = Session.forLesson(course, Progress(), Fixture.lesson1, t0, seed = 3, clock = { t0 })
        val log = play(s).map { it.first }
        for (id in Fixture.lesson1.teach.take(5)) {
            val positions = log.withIndex().filter { (_, ex) -> ex.itemId == id && ex !is Teach && ex.kind != ExerciseKind.PAIRS }.map { it.index }
            assertTrue("$id tested ${positions.size} times", positions.size >= 2)
            assertTrue("$id repeated too soon: $positions", positions[1] - positions[0] >= 2)
        }
    }

    @Test
    fun `a mistake brings the item back, but not forever`() {
        val s = Session.forLesson(course, Progress(), Fixture.lesson1, t0, seed = 5, clock = { t0 })
        // A learner who gets the owl wrong every single time.
        val log = play(s) { ex, _ ->
            if (ex.itemId == "s:G17" && ex is MultipleChoice) Answer.Pick((ex.correct + 1) % ex.choices.size) else ex.solution()
        }
        val owl = log.filter { (ex, _) -> ex.itemId == "s:G17" && ex !is Teach && ex.kind != ExerciseKind.PAIRS }
        assertTrue(owl.size >= 2)
        assertTrue("asked ${owl.size} times", owl.size <= Session.MAX_APPEARANCES)
        assertTrue(s.result().completed)
    }

    @Test
    fun `a wrong pick is recorded as a confusion and fed back`() {
        val s = Session.forLesson(course, Progress(), Fixture.lesson1, t0, seed = 11, clock = { t0 })
        var confusedWith: String? = null
        play(s) { ex, _ ->
            if (confusedWith == null && ex is MultipleChoice && ex.kind == ExerciseKind.SIGN_TO_SOUND) {
                val wrong = ex.choices.indices.first { it != ex.correct }
                confusedWith = ex.choices[wrong].itemId
                Answer.Pick(wrong)
            } else ex.solution()
        }
        val result = s.result()
        assertNotNull(confusedWith)
        assertTrue(result.confusions.any { it.second == confusedWith })
        val p = Recording.apply(course, Progress(), result).progress
        assertTrue(p.confusions.values.sum() >= 1)
    }

    @Test
    fun `reviews only bring back what is fading`() {
        val p = afterLessons("l1", "l2")
        // The next morning almost nothing is due; a month later plenty is.
        val soon = Knowledge(course, p, t0 + 2 * day).due()
        val later = Knowledge(course, p, t0 + 40 * day).due()
        assertTrue(later.size > soon.size)
        val s = Session.forReview(course, p, t0 + 40 * day, seed = 2, clock = { t0 + 40 * day })
        assertNotNull(s)
        val log = play(s!!)
        assertTrue(log.isNotEmpty())
        assertFalse(log.any { it.first is Teach })
    }

    @Test
    fun `the word to sound out is one sounded out least`() {
        // After lessons 1 and 2, lesson 3 could stretch to ḥnꜥ, jn or pt; the other two are worn.
        val worn = mapOf(
            ExerciseFactory.soundedOut("w:jn") to 3,
            ExerciseFactory.soundedOut("w:pt") to 2,
            ExerciseFactory.soundedOut("w:Hna") to 1,
        )
        val before = afterLessons("l1", "l2")
        val p = before.copy(counters = before.counters + worn)
        val now = t0 + 10 * day
        val offered = (1L..8L).flatMap { seed ->
            val s = Session.forLesson(course, p, Fixture.lesson3, now, seed = seed, clock = { now })
            play(s).map { it.first }.filter { it.kind == ExerciseKind.SOUND_OUT }.map { it.itemId }
        }
        assertTrue("never sounded anything out", offered.isNotEmpty())
        assertEquals(setOf("w:Hna"), offered.toSet())
    }

    @Test
    fun `nobody's own name is a word to sound out`() {
        // jtj, Iti, is written with signs met by lesson 3 and has never been sounded out, so it
        // comes before ḥnꜥ, jn and pt; but only as long as it is not someone's own name.
        val worn = mapOf(
            ExerciseFactory.soundedOut("w:jn") to 3,
            ExerciseFactory.soundedOut("w:pt") to 2,
            ExerciseFactory.soundedOut("w:Hna") to 1,
        )
        val before = afterLessons("l1", "l2")
        val p = before.copy(counters = before.counters + worn)
        val now = t0 + 10 * day
        fun offered(name: WordItem): Set<String> {
            val unit = course.units.single()
            val names = Lesson("l7", "Names", "Names", "A1", teach = listOf(name.id))
            val withName = course.copy(units = listOf(unit.copy(lessons = unit.lessons + names)), items = course.items + name)
            return (1L..8L).flatMap { seed ->
                val s = Session.forLesson(withName, p, Fixture.lesson3, now, seed = seed, clock = { now })
                play(s).map { it.first }.filter { it.kind == ExerciseKind.SOUND_OUT }.map { it.itemId }
            }.toSet()
        }
        val iti = WordItem("w:jtj", "jtj", "M17-X1-M17-A1", "Iti", Pos.NAME, determinative = "A1")
        assertEquals(setOf("w:jtj"), offered(iti.copy(person = false)))
        assertEquals(setOf("w:Hna"), offered(iti.copy(person = true)))
    }

    /** The items a sitting of lesson 3 asks about, one question each; it practises s:I9 and s:D21. */
    private fun askedInLesson3(p: Progress, now: Long, seed: Long): Pair<List<String>, Progress> {
        val s = Session.forLesson(course, p, Fixture.lesson3, now, seed = seed, clock = { now })
        val asked = play(s).map { it.first }.filter { it !is Teach && it.kind != ExerciseKind.PAIRS }.map { it.itemId }
        return asked to Recording.apply(course, p, s.result()).progress
    }

    @Test
    fun `a lesson does not practise what is known and fresh`() {
        val before = afterLessons("l1", "l2")
        val now = t0 + 60 * day
        fun with(viper: Memory) = before.copy(
            memories = before.memories.mapValues { (_, m) -> m.copy(stability = 60.0, lastReview = now - day) } + ("s:I9" to viper),
        )
        val known = before.memory("s:I9")!!.copy(stability = 60.0, lastReview = now - day)
        for (seed in 1L..8L) {
            assertFalse("known and fresh, asked all the same", "s:I9" in askedInLesson3(with(known), now, seed).first)
            assertTrue("faded, not asked", "s:I9" in askedInLesson3(with(known.copy(lastReview = t0 - 300 * day)), now, seed).first)
            assertTrue("not known yet, not asked", "s:I9" in askedInLesson3(with(known.copy(stability = 1.0, lastReview = now - day / 4)), now, seed).first)
        }
    }

    @Test
    fun `a word practised in one sitting of a lesson is not practised again in the next`() {
        val before = afterLessons("l1", "l2")
        val now = t0 + 60 * day
        val p = before.copy(memories = before.memories.mapValues { (_, m) -> m.copy(stability = 1.0, lastReview = now - day / 4) })
        for (seed in 1L..8L) {
            val (first, after) = askedInLesson3(p, now, seed)
            assertTrue("s:I9" in first && "s:D21" in first)
            assertFalse("one sitting is enough for lesson 3", after.isCompleted("l3"))
            val (second, _) = askedInLesson3(after, now + 60_000, seed + 100)
            assertTrue("asked again: $second", "s:I9" !in second && "s:D21" !in second)
        }
    }

    @Test
    fun `memory stays modest after one lesson and grows with spaced reviews`() {
        val p = afterLessons("l1")
        val owl = p.memory("s:G17")!!
        assertTrue("stability ${owl.stability}", owl.stability < 5.0)
    }

    @Test
    fun `abandoning a lesson keeps the effort but not the completion`() {
        val s = Session.forLesson(course, Progress(), Fixture.lesson1, t0, seed = 9, clock = { t0 })
        repeat(5) { s.advance()?.let { s.submit(it.solution()) } }
        val result = s.result()
        assertFalse(result.completed)
        val p = Recording.apply(course, Progress(), result).progress
        assertFalse(p.isCompleted("l1"))
        assertTrue(p.memories.isNotEmpty())
    }

    @Test
    fun `awards are earned once, for the real thing`() {
        var p = Progress()
        var now = t0
        val earned = mutableListOf<String>()
        for (lesson in course.lessons) {
            var sittings = 0
            while (!p.isCompleted(lesson.id) && sittings++ < 5) {
                val s = Session.forLesson(course, p, lesson, now, seed = 4, clock = { now })
                play(s)
                val rec = Recording.apply(course, p, s.result())
                earned += rec.newAwards.map { it.id }
                p = rec.progress
                now += day
            }
        }
        assertTrue("a:read" in earned)
        assertTrue("a:days" in earned)
        assertEquals(earned.size, earned.toSet().size)
    }
}
