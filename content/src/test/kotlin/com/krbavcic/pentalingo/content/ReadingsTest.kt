package com.krbavcic.pentalingo.content

import com.krbavcic.pentalingo.engine.SignReading
import com.krbavcic.pentalingo.engine.SignReading.Reads
import com.krbavcic.pentalingo.engine.SignReading.Repeats
import com.krbavcic.pentalingo.engine.SignReading.Silent
import com.krbavcic.pentalingo.engine.readingsInWord
import com.krbavcic.pentalingo.engine.signRoleInWord
import com.krbavcic.pentalingo.engine.soundIn
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.script.Mdc
import com.krbavcic.pentalingo.script.Translit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A word's sign-by-sign breakdown gives each sign the value it has in that word. */
class ReadingsTest {

    private val course = MIDDLE_EGYPTIAN

    private fun readings(wordId: String): List<SignReading> = readingsInWord(course, course.require(wordId) as WordItem)

    private fun said(wordId: String): List<String> = readings(wordId).map { r -> soundIn(course, r) ?: "-" }

    @Test
    fun `the throne is ws in Osiris and ꜣs in Isis, not st`() {
        assertEquals(listOf("ws", "jr", "-"), said("w:wsjr"))
        assertEquals(listOf("ꜣs", "t", "-", "-"), said("w:Ast"))
    }

    @Test
    fun `the feather is šw in Shu, with its complements on either side`() {
        val r = readings("w:Sw")
        assertEquals(Reads("N37", "š"), r[0])
        assertEquals(Reads("H6", "šw"), r[1])
        assertEquals(Repeats("G43", "w"), r[2])
        assertEquals(Silent("A40", classifies = true), r[3])
        assertEquals(listOf("mꜣꜥt", "t", "-", "-"), said("w:mAat"))
    }

    @Test
    fun `the village sign is the word njwt where it stands for town`() {
        assertEquals(listOf("njwt", "t", "-"), said("w:njwt"))
        assertEquals(Repeats("X1", "t"), readings("w:njwt")[1])
    }

    @Test
    fun `complements repeat what the sign before them spelled`() {
        assertEquals(listOf(Reads("F35", "nfr"), Repeats("I9", "f"), Repeats("D21", "r")), readings("w:nfr"))
    }

    @Test
    fun `a word's own determinative is silent, even a sign that is read in other words`() {
        // The sun disk is the word rꜥ, but after hrw "day" it only marks a time.
        assertEquals(Silent("N5", classifies = true), readings("w:hrw").last())
        // The beer jug could repeat ḥnqt; it marks beer instead.
        assertEquals(Silent("W22", classifies = true), readings("w:Hnqt").last())
    }

    @Test
    fun `the sun disk alone writes hrw in ẖrt-hrw`() {
        assertEquals(Reads("N5", "hrw"), readings("w:Xrthrw").last())
    }

    @Test
    fun `ḏws reads its s, after a w that only repeats`() {
        assertEquals(listOf(Reads("N26", "ḏw"), Repeats("G43", "w"), Reads("S29", "s")), readings("w:Dws"))
    }

    @Test
    fun `the lotus spells ḫꜣ inside a word, and the vulture after it repeats its ꜣ`() {
        for (id in listOf("w:mxAt", "w:sxA", "w:xAm", "w:wxA", "w:nxAw")) {
            val r = readings(id)
            val lotus = r.indexOfFirst { it.code == "M12" }
            assertEquals(id, Reads("M12", "ḫꜣ"), r[lotus])
            assertEquals(id, Repeats("G1", "ꜣ"), r[lotus + 1])
        }
    }

    @Test
    fun `Busiris writes its w`() {
        assertEquals(listOf(Reads("R11", "ḏd"), Repeats("R11", "ḏd"), Reads("G43", "w"), Silent("O49", classifies = true)), readings("w:Ddw"))
    }

    @Test
    fun `only the stroke is called a stroke`() {
        fun role(wordId: String, code: String) = signRoleInWord(course, readings(wordId).first { it.code == code })
        assertEquals(Translit.display("ḫꜣ · lotus"), role("w:mxAt", "M12"))
        assertEquals(Translit.display("ḏbꜥ · raised finger"), role("w:Dba", "D50"))
        assertEquals("silent · raised finger", role("w:mtj", "D50"))
        assertEquals("silent · coil of rope", role("w:HAtt", "V1"))
        for (word in course.words) for (reading in readings(word.id)) {
            val stroke = signRoleInWord(course, reading).startsWith("stroke")
            assertEquals("${word.id} ${reading.code}", reading.code == "Z1", stroke)
        }
    }

    @Test
    fun `in the balance the forearm goes with the m, and the branch only marks wood`() {
        assertEquals(
            listOf("m · owl", "m · forearm", "ḫꜣ · lotus", "ꜣ · Egyptian vulture", "t · bread loaf", "silent · barring, damming", "silent · wood")
                .map(Translit::display),
            readings("w:mxAt").map { signRoleInWord(course, it) },
        )
        assertEquals(Repeats("D36", "m"), readings("w:mxAt")[1])
    }

    @Test
    fun `what a word says of its own signs is about signs it has`() {
        for (word in course.words) for (code in word.reads.keys + word.marks.keys) {
            assertTrue("${word.id} has no $code", code in Mdc.parse(word.mdc).signs)
        }
    }

    /**
     * A sign the engine cannot place in a word is labelled with its usual sound. That is right for a
     * letter written loosely (t for ṯ, d for ḏ, an ending left unread), and wrong for any other sign:
     * the beer jug is no ḥnqt in ds “jug”. Such a word says what the sign does, in reads or marks.
     */
    @Test
    fun `no card names a sound that its word does not have`() {
        val loose = setOf("X1", "D46", "G43", "M17")
        val wrong = course.words.flatMap { word ->
            val letters = Translit.normalize(word.translit)
            readingsInWord(course, word).filterIsInstance<SignReading.Unexplained>().filter { it.code !in loose }.filter { reading ->
                val usual = course.signFor(reading.code)?.sounds?.firstOrNull()
                usual != null && Translit.normalize(usual) !in letters
            }.map { "${word.id} ${it.code}" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `a sign says what it does in this word`() {
        fun roles(id: String) = readings(id).map { signRoleInWord(course, it) }
        fun check(id: String, vararg expected: String) = assertEquals(id, expected.map(Translit::display), roles(id))
        // The viper of an older jtf marks nothing.
        check("w:jt", "j · flowering reed", "t · bread loaf", "silent · horned viper", "silent · man, male person")
        check("w:qd", "qd · builder’s level", "d · hand", "qd · pot", "silent · writing, abstract ideas")
        check("w:zj", "j · flowering reed", "jz · bolt with legs", "silent · coming and going")
        check("w:bjA", "b · foot", "j · flowering reed", "bjꜣ · well with water", "bjꜣ · tusk", "silent · foreign land, desert")
        assertEquals(listOf("m", "silent · force, effort"), listOf("w:mk", "w:nHm").map { id ->
            signRoleInWord(course, readings(id).first { it.code == "D36" }).removeSuffix(" · forearm")
        })
    }
}
