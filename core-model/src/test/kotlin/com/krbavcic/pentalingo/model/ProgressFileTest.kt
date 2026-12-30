package com.krbavcic.pentalingo.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressFileTest {

    private val day = 86_400_000L

    /** Two devices that share a past: the first two days on one, then each on its own. */
    private val phone = Progress(
        memories = mapOf(
            "s:G17" to Memory(4.0, 5.0, lastReview = 9 * day, firstSeen = day, reps = 5, bestTier = 1),
            "w:nfr" to Memory(2.0, 5.0, lastReview = 2 * day, firstSeen = 2 * day, bestTier = 2),
        ),
        lessons = mapOf("l1" to LessonRecord(2, 0.8, day, 9 * day)),
        awards = mapOf("a:maat" to 5 * day),
        studyDays = setOf(1, 2, 9),
        confusions = mapOf("s:V28|s:Aa1" to 3),
        counters = mapOf("h" to 4),
        textsRead = setOf("t:offering"),
        answered = 100, correct = 80, nearlyRight = 5, secondsStudied = 900,
    )
    private val tablet = Progress(
        memories = mapOf(
            "s:G17" to Memory(1.0, 6.0, lastReview = 4 * day, firstSeen = day, reps = 3, lapses = 1, bestTier = 2, everLapsed = true),
            "w:pr" to Memory(3.0, 4.0, lastReview = 5 * day, firstSeen = 4 * day),
        ),
        lessons = mapOf("l1" to LessonRecord(1, 0.9, day, day), "l2" to LessonRecord(1, 1.0, 5 * day, 5 * day)),
        awards = mapOf("a:maat" to 4 * day, "a:scarab" to 5 * day),
        studyDays = setOf(1, 2, 4, 5),
        counters = mapOf("h" to 2, "peek" to 1),
        revealed = setOf("s2"),
        answered = 60, correct = 55, secondsStudied = 1_200,
    )

    @Test
    fun `a file gives back exactly the progress it was made from`() {
        val read = ProgressFile.read(ProgressFile.of(phone, "0.8.0", 10 * day).encode())
        assertEquals(ProgressFile.Read.Found(ProgressFile("perankh", 1, "0.8.0", 10 * day, phone)), read)
    }

    @Test
    fun `other files, damaged ones and later formats are told apart`() {
        val good = ProgressFile.of(phone, "0.8.0", 1).encode()
        for (bad in listOf("", "hello", "[]", "{}", "null", """{"app":"bushlines","format":1}""", good.dropLast(20), good.replace("\"perankh\"", "\"other\""))) {
            assertEquals(bad.take(40), ProgressFile.Read.NotProgress, ProgressFile.read(bad))
        }
        // A later format need not look like this one at all beyond its header.
        assertEquals(ProgressFile.Read.TooNew, ProgressFile.read("""{"app":"perankh","format":2,"learned":[1,2]}"""))
        // A field this version does not know is no obstacle within the same format.
        assertTrue(ProgressFile.read(good.replaceFirst("{", """{"device":"x",""")) is ProgressFile.Read.Found)
    }

    @Test
    fun `merging loses nothing, and the later review counts`() {
        val both = phone.mergedWith(tablet)
        assertEquals(setOf("s:G17", "w:nfr", "w:pr"), both.memories.keys)
        val owl = both.memories.getValue("s:G17")
        assertEquals(4.0, owl.stability, 0.0)
        assertEquals(5, owl.reps)
        assertEquals("the hardest question passed on either", 2, owl.bestTier)
        assertTrue("forgotten once on either", owl.everLapsed)
        assertEquals(LessonRecord(2, 0.9, day, 9 * day), both.lessons["l1"])
        assertTrue("l2" in both.lessons)
        assertEquals(mapOf("a:maat" to 4 * day, "a:scarab" to 5 * day), both.awards)
        assertEquals(setOf(1L, 2L, 4L, 5L, 9L), both.studyDays)
        assertEquals(mapOf("h" to 4, "peek" to 1), both.counters)
        assertEquals(setOf("t:offering"), both.textsRead)
        assertEquals(setOf("s2"), both.revealed)
        // Answers and right answers stay together; a shared past is not counted twice.
        assertEquals(Triple(100, 80, 5), Triple(both.answered, both.correct, both.nearlyRight))
        assertEquals(1_200, both.secondsStudied)
    }

    @Test
    fun `order and repetition change nothing, and an empty device takes the file as it is`() {
        val both = phone.mergedWith(tablet)
        assertEquals(both, tablet.mergedWith(phone))
        assertEquals(both, both.mergedWith(tablet))
        assertEquals(phone, phone.mergedWith(phone))
        assertEquals(phone, Progress().mergedWith(phone))
        assertEquals(phone, phone.mergedWith(Progress()))
        val twin = Memory(3.0, 5.0, lastReview = day, firstSeen = day)
        val a = Progress(memories = mapOf("s:G17" to twin))
        val b = Progress(memories = mapOf("s:G17" to twin.copy(stability = 2.0)))
        assertEquals(a.mergedWith(b), b.mergedWith(a))
        assertFalse(a == b)
    }
}
