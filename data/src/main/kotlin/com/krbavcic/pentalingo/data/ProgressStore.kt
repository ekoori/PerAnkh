package com.krbavcic.pentalingo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.krbavcic.pentalingo.model.GlyphColours
import com.krbavcic.pentalingo.model.Progress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store: DataStore<Preferences> by preferencesDataStore("pentalingo")

/** The learner's choices that are not progress. */
data class Settings(
    val sounds: Boolean = true,
    /** Play a word's pronunciation as soon as it appears. */
    val autoplay: Boolean = true,
    /** Tester mode: a report button on every lesson screen, and the switches below. */
    val tester: Boolean = false,
    /** Tester mode: open any lesson, in any order. */
    val openAnyLesson: Boolean = false,
    /** Tester mode: a button that answers the current exercise correctly. */
    val answerButton: Boolean = false,
    /** Darker ink and paint on a plain, pale sheet. */
    val highContrast: Boolean = false,
    /** Text size, in percent of normal (the phone's own font size still applies on top). */
    val textScale: Int = 100,
    /** How hieroglyphs are coloured outside the codex. */
    val glyphColours: GlyphColours = GlyphColours.BY_ROLE,
    /** Per Ankh from GitHub: look once a day for a new release, and say when there is one. */
    val updateNotices: Boolean = false,
    /** The lesson last opened from the path: the path opens there, not at the next lesson to do. */
    val pathLesson: String? = null,
)

/**
 * Where progress lives between sessions: one JSON document in DataStore, read and written whole.
 *
 * The record is small — a few hundred memories — and always used whole, so a database would be
 * cost without benefit. Unreadable data yields a fresh [Progress] rather than a crash, and is kept
 * aside until a version that can read it comes along ([SavedProgress]).
 */
class ProgressStore(private val context: Context) {

    val progress: Flow<Progress> = context.store.data.map(SavedProgress::read)

    val settings: Flow<Settings> = context.store.data.map {
        Settings(
            sounds = it[SOUNDS] ?: true,
            autoplay = it[AUTOPLAY] ?: true,
            tester = it[TESTER] ?: false,
            openAnyLesson = it[OPEN_ANY] ?: false,
            answerButton = it[ANSWER_BUTTON] ?: false,
            highContrast = it[HIGH_CONTRAST] ?: false,
            textScale = it[TEXT_SCALE] ?: 100,
            glyphColours = it[GLYPH_COLOURS]?.let { name -> GlyphColours.entries.firstOrNull { c -> c.name == name } }
                ?: GlyphColours.BY_ROLE,
            updateNotices = it[UPDATE_NOTICES] ?: false,
            pathLesson = it[PATH_LESSON],
        )
    }

    suspend fun update(transform: (Progress) -> Progress) {
        context.store.edit { SavedProgress.update(it, transform) }
    }

    /** Brings back progress kept aside as unreadable, if this version can read it. */
    suspend fun recover() {
        if (context.store.data.first().let(SavedProgress::recoverable)) context.store.edit(SavedProgress::recover)
    }

    suspend fun setSounds(on: Boolean) {
        context.store.edit { it[SOUNDS] = on }
    }

    suspend fun setAutoplay(on: Boolean) {
        context.store.edit { it[AUTOPLAY] = on }
    }

    suspend fun setTester(on: Boolean) {
        context.store.edit { it[TESTER] = on }
    }

    suspend fun setOpenAnyLesson(on: Boolean) {
        context.store.edit { it[OPEN_ANY] = on }
    }

    suspend fun setAnswerButton(on: Boolean) {
        context.store.edit { it[ANSWER_BUTTON] = on }
    }

    suspend fun setHighContrast(on: Boolean) {
        context.store.edit { it[HIGH_CONTRAST] = on }
    }

    suspend fun setTextScale(percent: Int) {
        context.store.edit { it[TEXT_SCALE] = percent }
    }

    suspend fun setGlyphColours(colours: GlyphColours) {
        context.store.edit { it[GLYPH_COLOURS] = colours.name }
    }

    suspend fun setUpdateNotices(on: Boolean) {
        context.store.edit { it[UPDATE_NOTICES] = on }
    }

    suspend fun setPathLesson(id: String) {
        context.store.edit { if (it[PATH_LESSON] != id) it[PATH_LESSON] = id }
    }

    /** Forgets all progress, and with it where the path was left. Settings stay. */
    suspend fun reset() {
        context.store.edit {
            SavedProgress.clear(it)
            it.remove(PATH_LESSON)
        }
    }

    private companion object {
        val SOUNDS = booleanPreferencesKey("sounds")
        val AUTOPLAY = booleanPreferencesKey("autoplay")
        val TESTER = booleanPreferencesKey("tester")
        val OPEN_ANY = booleanPreferencesKey("tester-open-any-lesson")
        val ANSWER_BUTTON = booleanPreferencesKey("tester-answer-button")
        val HIGH_CONTRAST = booleanPreferencesKey("high-contrast")
        val TEXT_SCALE = intPreferencesKey("text-scale")
        val GLYPH_COLOURS = stringPreferencesKey("glyph-colours")
        val UPDATE_NOTICES = booleanPreferencesKey("update-notices")
        val PATH_LESSON = stringPreferencesKey("path-lesson")
    }
}
