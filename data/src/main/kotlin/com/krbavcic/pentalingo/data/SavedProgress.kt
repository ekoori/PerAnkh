package com.krbavcic.pentalingo.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.mergedWith
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Progress as [ProgressStore] keeps it: one JSON document.
 *
 * A document this version cannot read counts as no progress, so the app still opens, but it is
 * never written over. The first change moves it aside, and [recover] joins it back in once a
 * version that can read it is installed. (Up to 0.7.0 the next answer replaced it for good.)
 */
internal object SavedProgress {

    private val PROGRESS = stringPreferencesKey("progress-json")
    private val UNREADABLE = stringPreferencesKey("progress-json-unreadable")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun read(prefs: Preferences): Progress = prefs[PROGRESS]?.let(::decode) ?: Progress()

    fun update(prefs: MutablePreferences, transform: (Progress) -> Progress) {
        val raw = prefs[PROGRESS]
        val current = raw?.let(::decode)
        // Should it ever happen twice, the longer document holds more of the learner's work.
        if (raw != null && current == null && raw.length > (prefs[UNREADABLE]?.length ?: 0)) prefs[UNREADABLE] = raw
        prefs[PROGRESS] = json.encodeToString(Progress.serializer(), transform(current ?: Progress()))
    }

    fun recoverable(prefs: Preferences): Boolean = prefs[UNREADABLE]?.let(::decode) != null

    fun recover(prefs: MutablePreferences) {
        val kept = prefs[UNREADABLE]?.let(::decode) ?: return
        update(prefs) { it.mergedWith(kept) }
        prefs.remove(UNREADABLE)
    }

    fun clear(prefs: MutablePreferences) {
        prefs.remove(PROGRESS)
        prefs.remove(UNREADABLE)
    }

    private fun decode(raw: String): Progress? = try {
        json.decodeFromString(Progress.serializer(), raw)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}
