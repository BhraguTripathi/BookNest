package com.booknest.android.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.BookSourceType
import com.booknest.android.data.model.ReadingHistoryItem
import com.booknest.android.data.model.ReadingStats
import com.booknest.android.data.model.SourceToggles
import com.booknest.android.data.model.TasteItem
import com.booknest.android.data.model.UserProfile
import com.booknest.android.data.repository.AuthRepository
import com.booknest.android.data.repository.InternetArchiveSession
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile = UserProfile("guest", "Reader", "Guest reader", isGuest = true),
    val stats: ReadingStats = ReadingStats(),
    val sources: SourceToggles = SourceToggles(),
    val preferredLanguage: BookLanguage = BookLanguage.ENGLISH,
    val topSubjects: List<TasteItem> = emptyList(),
    val topAuthors: List<TasteItem> = emptyList(),
    val history: List<ReadingHistoryItem> = emptyList(),
    val iaSession: InternetArchiveSession = InternetArchiveSession()
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val libraryRepository: LibraryRepository,
    private val prefs: PreferencesRepository,
    private val iaSessionManager: InternetArchiveSessionManager
) : ViewModel() {

    private val baseState = combine(
        authRepository.activeProfile,
        libraryRepository.observeReadingStats(),
        prefs.sourceToggles,
        libraryRepository.observeTaste(limit = 6),
        libraryRepository.observeReadingHistory()
    ) { profile, stats, sources, taste, history ->
        ProfileUiState(
            profile = profile ?: UserProfile("guest", "Reader", "Guest reader", isGuest = true),
            stats = stats,
            sources = sources,
            topSubjects = taste.first,
            topAuthors = taste.second,
            history = history
        )
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        baseState,
        iaSessionManager.sessionState,
        prefs.preferredLanguage
    ) { base, iaSession, language ->
        base.copy(iaSession = iaSession, preferredLanguage = language)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(iaSession = iaSessionManager.sessionState.value)
    )

    fun refreshIaSession() {
        iaSessionManager.refreshSession()
    }

    suspend fun signInIa(email: String, password: String) =
        iaSessionManager.signInWithEmail(email, password)

    fun disconnectIaAccount() {
        iaSessionManager.disconnect()
    }

    fun toggleSource(source: BookSourceType, enabled: Boolean) {
        viewModelScope.launch {
            prefs.setSourceEnabled(source, enabled)
        }
    }

    fun setPreferredLanguage(language: BookLanguage) {
        viewModelScope.launch {
            prefs.setPreferredLanguage(language)
        }
    }

    fun updateName(newName: String) {
        val current = uiState.value.profile
        viewModelScope.launch {
            authRepository.updateDisplayName(current, newName)
        }
    }

    suspend fun generateExportJson(): String = libraryRepository.exportReadingDataJson()

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }
}
