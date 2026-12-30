package com.krbavcic.pentalingo.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.krbavcic.pentalingo.model.Memory
import com.krbavcic.pentalingo.model.Progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedProgressTest {

    // As they are on learners' phones: renaming either would lose their progress.
    private val saved = stringPreferencesKey("progress-json")
    private val aside = stringPreferencesKey("progress-json-unreadable")

    private val readable = """{"memories":{"s:G17":{"stability":4.0,"difficulty":5.0,"lastReview":9,"firstSeen":1}},"answered":7}"""
    private val unreadable = """{"memories":{"s:G17":{"stability":"four"}},"answered":7}"""

    @Test
    fun `progress is read and changed in place`() {
        val prefs = mutablePreferencesOf(saved to readable)
        assertEquals(7, SavedProgress.read(prefs).answered)
        SavedProgress.update(prefs) { it.copy(answered = it.answered + 1) }
        val after = SavedProgress.read(prefs)
        assertEquals(8, after.answered)
        assertEquals(Memory(4.0, 5.0, 9, 1), after.memory("s:G17"))
        assertNull(prefs[aside])
        assertFalse(SavedProgress.recoverable(prefs))
    }

    @Test
    fun `a first start has no progress and nothing to keep aside`() {
        val prefs = mutablePreferencesOf()
        assertEquals(Progress(), SavedProgress.read(prefs))
        SavedProgress.update(prefs) { it.copy(answered = 1) }
        assertEquals(1, SavedProgress.read(prefs).answered)
        assertNull(prefs[aside])
    }

    @Test
    fun `unreadable progress is moved aside, not written over`() {
        val prefs = mutablePreferencesOf(saved to unreadable)
        assertEquals(Progress(), SavedProgress.read(prefs))
        repeat(3) { SavedProgress.update(prefs) { it.copy(answered = it.answered + 1) } }
        assertEquals(3, SavedProgress.read(prefs).answered)
        assertEquals(unreadable, prefs[aside])
        // This version still cannot read it: it stays where it is.
        assertFalse(SavedProgress.recoverable(prefs))
        SavedProgress.recover(prefs)
        assertEquals(unreadable, prefs[aside])
    }

    @Test
    fun `once it can be read, it joins what was learned since`() {
        val prefs = mutablePreferencesOf(saved to """{"answered":2,"textsRead":["t:offering"]}""", aside to readable)
        assertTrue(SavedProgress.recoverable(prefs))
        SavedProgress.recover(prefs)
        val joined = SavedProgress.read(prefs)
        assertTrue(joined.isIntroduced("s:G17"))
        assertEquals(setOf("t:offering"), joined.textsRead)
        assertNull(prefs[aside])
    }

    @Test
    fun `starting again forgets both`() {
        val prefs = mutablePreferencesOf(saved to readable, aside to unreadable)
        SavedProgress.clear(prefs)
        assertEquals(mutablePreferencesOf(), prefs)
    }
}
