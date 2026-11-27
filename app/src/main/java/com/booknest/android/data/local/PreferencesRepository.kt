package com.booknest.android.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.booknest.android.core.ui.theme.ReaderTone
import com.booknest.android.data.model.BookSourceType
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.SourceToggles
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.bookNestDataStore: DataStore<Preferences> by preferencesDataStore(name = "booknest_prefs")

data class SavedAudioResume(
    val bookId: String,
    val itemIdentifier: String,
    val trackIndex: Int,
    val positionMs: Long
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        val GUEST_NAME = stringPreferencesKey("guest_name")
        val IS_GUEST = booleanPreferencesKey("is_guest")

        val FONT_SIZE_SP = intPreferencesKey("reader_font_size_sp")
        val READER_TONE = stringPreferencesKey("reader_tone")
        val READER_FONT = stringPreferencesKey("reader_font")
        val READER_SCROLL_MODE = booleanPreferencesKey("reader_scroll_mode")

        val SRC_GUTENBERG = booleanPreferencesKey("src_gutenberg")
        val SRC_ARCHIVE = booleanPreferencesKey("src_archive")
        val SRC_LENDING = booleanPreferencesKey("src_lending")
        val SRC_OPENSTAX = booleanPreferencesKey("src_openstax")
        val SRC_LIBRIVOX = booleanPreferencesKey("src_librivox")

        val AUDIO_SPEED = floatPreferencesKey("audio_speed")
        val AUDIO_BOOK_ID = stringPreferencesKey("audio_book_id")
        val AUDIO_ITEM_ID = stringPreferencesKey("audio_item_id")
        val AUDIO_TRACK_INDEX = intPreferencesKey("audio_track_index")
        val AUDIO_POSITION_MS = longPreferencesKey("audio_position_ms")
    }

    val onboardingCompleted: Flow<Boolean> = context.bookNestDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_DONE] ?: false
    }

    val activeUserId: Flow<String?> = context.bookNestDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_USER_ID]
    }

    val isGuestMode: Flow<Boolean> = context.bookNestDataStore.data.map { prefs ->
        prefs[Keys.IS_GUEST] ?: false
    }

    val guestName: Flow<String> = context.bookNestDataStore.data.map { prefs ->
        prefs[Keys.GUEST_NAME] ?: "Reader"
    }

    val readerPreferences: Flow<ReaderPreferences> = context.bookNestDataStore.data.map { prefs ->
        ReaderPreferences(
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18).coerceIn(14, 28),
            tone = runCatching {
                ReaderTone.valueOf(prefs[Keys.READER_TONE] ?: ReaderTone.WHITE.name)
            }.getOrDefault(ReaderTone.WHITE),
            fontFace = runCatching {
                ReaderFontFace.valueOf(prefs[Keys.READER_FONT] ?: ReaderFontFace.SERIF.name)
            }.getOrDefault(ReaderFontFace.SERIF),
            scrollMode = prefs[Keys.READER_SCROLL_MODE] ?: false
        )
    }

    val sourceToggles: Flow<SourceToggles> = context.bookNestDataStore.data.map { prefs ->
        SourceToggles(
            gutenberg = prefs[Keys.SRC_GUTENBERG] ?: true,
            archive = prefs[Keys.SRC_ARCHIVE] ?: true,
            lending = prefs[Keys.SRC_LENDING] ?: true,
            openstax = prefs[Keys.SRC_OPENSTAX] ?: true,
            librivox = prefs[Keys.SRC_LIBRIVOX] ?: true
        )
    }

    val audioPlaybackSpeed: Flow<Float> = context.bookNestDataStore.data.map { prefs ->
        prefs[Keys.AUDIO_SPEED] ?: 1.0f
    }

    val savedAudioResume: Flow<SavedAudioResume?> = context.bookNestDataStore.data.map { prefs ->
        val bookId = prefs[Keys.AUDIO_BOOK_ID]
        val itemId = prefs[Keys.AUDIO_ITEM_ID]
        if (bookId != null && itemId != null) {
            SavedAudioResume(
                bookId = bookId,
                itemIdentifier = itemId,
                trackIndex = prefs[Keys.AUDIO_TRACK_INDEX] ?: 0,
                positionMs = prefs[Keys.AUDIO_POSITION_MS] ?: 0L
            )
        } else null
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.bookNestDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setActiveUser(userId: String) {
        context.bookNestDataStore.edit {
            it[Keys.ACTIVE_USER_ID] = userId
            it[Keys.IS_GUEST] = false
            it[Keys.ONBOARDING_DONE] = true
        }
    }

    suspend fun setGuestSession(name: String = "Reader") {
        context.bookNestDataStore.edit {
            it.remove(Keys.ACTIVE_USER_ID)
            it[Keys.IS_GUEST] = true
            it[Keys.GUEST_NAME] = name
            it[Keys.ONBOARDING_DONE] = true
        }
    }

    suspend fun updateGuestName(name: String) {
        context.bookNestDataStore.edit { it[Keys.GUEST_NAME] = name.trim().ifEmpty { "Reader" } }
    }

    suspend fun clearSession() {
        context.bookNestDataStore.edit {
            it.remove(Keys.ACTIVE_USER_ID)
            it[Keys.IS_GUEST] = false
        }
    }

    suspend fun updateReaderPreferences(transform: (ReaderPreferences) -> ReaderPreferences) {
        context.bookNestDataStore.edit { prefs ->
            val current = ReaderPreferences(
                fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18).coerceIn(14, 28),
                tone = runCatching {
                    ReaderTone.valueOf(prefs[Keys.READER_TONE] ?: ReaderTone.WHITE.name)
                }.getOrDefault(ReaderTone.WHITE),
                fontFace = runCatching {
                    ReaderFontFace.valueOf(prefs[Keys.READER_FONT] ?: ReaderFontFace.SERIF.name)
                }.getOrDefault(ReaderFontFace.SERIF),
                scrollMode = prefs[Keys.READER_SCROLL_MODE] ?: false
            )
            val updated = transform(current)
            prefs[Keys.FONT_SIZE_SP] = updated.fontSizeSp.coerceIn(14, 28)
            prefs[Keys.READER_TONE] = updated.tone.name
            prefs[Keys.READER_FONT] = updated.fontFace.name
            prefs[Keys.READER_SCROLL_MODE] = updated.scrollMode
        }
    }

    suspend fun setSourceEnabled(source: BookSourceType, enabled: Boolean) {
        if (source.alwaysOn) return
        context.bookNestDataStore.edit { prefs ->
            when (source) {
                BookSourceType.GUTENBERG -> prefs[Keys.SRC_GUTENBERG] = enabled
                BookSourceType.INTERNET_ARCHIVE -> prefs[Keys.SRC_ARCHIVE] = enabled
                BookSourceType.OPEN_LIBRARY_LENDING -> prefs[Keys.SRC_LENDING] = enabled
                BookSourceType.OPENSTAX -> prefs[Keys.SRC_OPENSTAX] = enabled
                BookSourceType.LIBRIVOX -> prefs[Keys.SRC_LIBRIVOX] = enabled
                BookSourceType.OPEN_LIBRARY -> Unit
            }
        }
    }

    suspend fun setAudioSpeed(speed: Float) {
        context.bookNestDataStore.edit { it[Keys.AUDIO_SPEED] = speed }
    }

    suspend fun saveAudioProgress(bookId: String, itemIdentifier: String, trackIndex: Int, positionMs: Long) {
        context.bookNestDataStore.edit {
            it[Keys.AUDIO_BOOK_ID] = bookId
            it[Keys.AUDIO_ITEM_ID] = itemIdentifier
            it[Keys.AUDIO_TRACK_INDEX] = trackIndex
            it[Keys.AUDIO_POSITION_MS] = positionMs
        }
    }
}
