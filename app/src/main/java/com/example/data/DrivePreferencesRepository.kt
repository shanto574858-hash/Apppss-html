package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.PinnedDrive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.drivePrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "drive_code_preferences"
)

class DrivePreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val ACTIVE_DRIVE = stringPreferencesKey("active_pinned_drive")
        val SAVED_DRIVES = stringPreferencesKey("saved_pinned_drives")
        val GOOGLE_EMAIL = stringPreferencesKey("google_account_email")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size_sp")
        val WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
    }

    val activePinnedDrive: Flow<PinnedDrive?> = context.drivePrefsDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_DRIVE]?.let { raw ->
            runCatching { json.decodeFromString<PinnedDrive>(raw) }.getOrNull()
        }
    }

    val savedPinnedDrives: Flow<List<PinnedDrive>> = context.drivePrefsDataStore.data.map { prefs ->
        prefs[Keys.SAVED_DRIVES]?.let { raw ->
            runCatching { json.decodeFromString<List<PinnedDrive>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    val googleAccountEmail: Flow<String?> = context.drivePrefsDataStore.data.map { prefs ->
        prefs[Keys.GOOGLE_EMAIL]
    }

    val editorFontSizeSp: Flow<Int> = context.drivePrefsDataStore.data.map { prefs ->
        prefs[Keys.EDITOR_FONT_SIZE] ?: 14
    }

    val wordWrapEnabled: Flow<Boolean> = context.drivePrefsDataStore.data.map { prefs ->
        prefs[Keys.WORD_WRAP] ?: true
    }

    suspend fun pinDrive(drive: PinnedDrive) {
        context.drivePrefsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_DRIVE] = json.encodeToString(drive)
            val existing = prefs[Keys.SAVED_DRIVES]?.let { raw ->
                runCatching { json.decodeFromString<List<PinnedDrive>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()

            val updated = buildList {
                add(drive)
                addAll(existing.filterNot {
                    it.sourceType == drive.sourceType && it.locationId == drive.locationId
                })
            }.take(12)

            prefs[Keys.SAVED_DRIVES] = json.encodeToString(updated)
        }
    }

    suspend fun removeSavedDrive(driveId: String) {
        context.drivePrefsDataStore.edit { prefs ->
            val existing = prefs[Keys.SAVED_DRIVES]?.let { raw ->
                runCatching { json.decodeFromString<List<PinnedDrive>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val remaining = existing.filterNot { it.id == driveId }
            prefs[Keys.SAVED_DRIVES] = json.encodeToString(remaining)

            val active = prefs[Keys.ACTIVE_DRIVE]?.let { raw ->
                runCatching { json.decodeFromString<PinnedDrive>(raw) }.getOrNull()
            }
            if (active?.id == driveId) {
                val next = remaining.firstOrNull()
                if (next != null) {
                    prefs[Keys.ACTIVE_DRIVE] = json.encodeToString(next)
                } else {
                    prefs.remove(Keys.ACTIVE_DRIVE)
                }
            }
        }
    }

    suspend fun setGoogleAccountEmail(email: String?) {
        context.drivePrefsDataStore.edit { prefs ->
            if (email.isNullOrBlank()) {
                prefs.remove(Keys.GOOGLE_EMAIL)
            } else {
                prefs[Keys.GOOGLE_EMAIL] = email
            }
        }
    }

    suspend fun setEditorFontSize(fontSizeSp: Int) {
        context.drivePrefsDataStore.edit { prefs ->
            prefs[Keys.EDITOR_FONT_SIZE] = fontSizeSp.coerceIn(11, 22)
        }
    }

    suspend fun setWordWrap(enabled: Boolean) {
        context.drivePrefsDataStore.edit { prefs ->
            prefs[Keys.WORD_WRAP] = enabled
        }
    }
}
