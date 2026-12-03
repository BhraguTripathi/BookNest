package com.booknest.android.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.OfflineDownloadInfo
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.SourceToggles
import com.booknest.android.data.repository.ActiveLoan
import com.booknest.android.data.repository.BookCatalogRepository
import com.booknest.android.data.repository.BookContentRepository
import com.booknest.android.data.repository.BorrowDuration
import com.booknest.android.data.repository.InternetArchiveSession
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.LibraryRepository
import com.booknest.android.data.repository.OfflineDownloadManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookDetailUiState(
    val book: Book? = null,
    val isLoading: Boolean = true,
    val description: String? = null,
    val onShelf: Boolean = false,
    val isInLibrary: Boolean = false,
    val progressPct: Float = 0f,
    val savedMode: ReaderMode? = null,
    val totalReadSeconds: Long = 0L,
    val sessionsCount: Int = 0,
    val highlightsCount: Int = 0,
    val bookmarksCount: Int = 0,
    val sources: SourceToggles = SourceToggles(),
    val relatedBooks: List<Book> = emptyList(),
    val iaSession: InternetArchiveSession = InternetArchiveSession(),
    val activeLoan: ActiveLoan? = null,
    val isBorrowActionRunning: Boolean = false,
    val canDownloadOffline: Boolean = false,
    val offlineInfo: OfflineDownloadInfo? = null,
    val isDownloadingOffline: Boolean = false,
    val offlineProgress: Float = 0f,
    val offlineStatusLabel: String? = null,
    val statusNotice: String? = null
)

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: BookCatalogRepository,
    private val contentRepository: BookContentRepository,
    private val libraryRepository: LibraryRepository,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val prefs: PreferencesRepository,
    private val iaSessionManager: InternetArchiveSessionManager
) : ViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle["bookId"])

    private val _uiState = MutableStateFlow(BookDetailUiState(iaSession = iaSessionManager.sessionState.value))
    val uiState: StateFlow<BookDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { iaSessionManager.processExpiredLoans() }
        }

        viewModelScope.launch {
            iaSessionManager.sessionState.collect { session ->
                _uiState.update { it.copy(iaSession = session) }
            }
        }

        viewModelScope.launch {
            iaSessionManager.observeLoanForBook(bookId).collect { loan ->
                _uiState.update {
                    it.copy(activeLoan = loan?.takeUnless { l -> l.isExpired() })
                }
            }
        }

        viewModelScope.launch {
            offlineDownloadManager.observeForBook(bookId).collect { info ->
                _uiState.update { it.copy(offlineInfo = info) }
            }
        }

        viewModelScope.launch {
            val loaded = catalogRepository.getBook(bookId)
            _uiState.update {
                it.copy(
                    book = loaded,
                    isLoading = false,
                    description = loaded?.blurb,
                    canDownloadOffline = loaded?.let(offlineDownloadManager::canDownloadForOffline) ?: false
                )
            }

            if (loaded != null) {
                launch {
                    val desc = catalogRepository.fetchWorkDescription(loaded)
                    if (!desc.isNullOrBlank()) {
                        _uiState.update { it.copy(description = desc) }
                    }
                }
                launch {
                    val subject = loaded.genre ?: loaded.subjects.firstOrNull() ?: "fiction"
                    val related = catalogRepository.booksBySubject(subject, limit = 8)
                        .filterNot { it.id == loaded.id }
                    _uiState.update { it.copy(relatedBooks = related) }
                }
            }
        }

        viewModelScope.launch {
            combine(
                libraryRepository.observeLibraryEntry(bookId),
                libraryRepository.observeHighlights(bookId),
                libraryRepository.observeBookmarks(bookId),
                prefs.sourceToggles
            ) { entry, highlights, bookmarks, sources ->
                Quad(entry, highlights.size, bookmarks.size, sources)
            }.collect { (entry, hCount, bCount, sources) ->
                val visibleInLibrary = entry != null && !entry.hidden && (entry.onShelf || entry.progressPct > 0f)
                _uiState.update {
                    it.copy(
                        onShelf = entry?.onShelf == true,
                        isInLibrary = visibleInLibrary,
                        progressPct = if (entry?.hidden == true) 0f else (entry?.progressPct ?: 0f),
                        savedMode = entry?.mode?.let { m ->
                            runCatching { ReaderMode.valueOf(m) }.getOrNull()
                        },
                        totalReadSeconds = entry?.totalSeconds ?: 0L,
                        sessionsCount = entry?.sessionsCount ?: 0,
                        highlightsCount = hCount,
                        bookmarksCount = bCount,
                        sources = sources
                    )
                }
            }
        }
    }

    fun refreshIaSession() {
        iaSessionManager.refreshSession()
        viewModelScope.launch {
            runCatching { iaSessionManager.processExpiredLoans() }
        }
    }

    suspend fun signInIa(email: String, password: String) =
        iaSessionManager.signInWithEmail(email, password)

    fun borrowAndProceed(
        duration: BorrowDuration,
        onReadyToOpen: () -> Unit
    ) {
        val book = _uiState.value.book ?: return
        if (_uiState.value.isBorrowActionRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBorrowActionRunning = true, statusNotice = null) }
            val itemId = contentRepository.resolveLendingItemId(book)
            if (itemId.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isBorrowActionRunning = false,
                        statusNotice = "No lending edition found for this book."
                    )
                }
                return@launch
            }
            val res = iaSessionManager.borrowBook(
                identifier = itemId,
                bookId = book.id,
                bookTitle = book.title,
                duration = duration
            )
            _uiState.update {
                it.copy(
                    isBorrowActionRunning = false,
                    activeLoan = res.loan ?: it.activeLoan,
                    statusNotice = res.message
                )
            }
            onReadyToOpen()
        }
    }

    fun returnActiveLoan() {
        val loan = _uiState.value.activeLoan ?: return
        if (_uiState.value.isBorrowActionRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBorrowActionRunning = true, statusNotice = null) }
            val res = iaSessionManager.returnBook(identifier = loan.itemId, bookId = bookId)
            _uiState.update {
                it.copy(
                    isBorrowActionRunning = false,
                    activeLoan = null,
                    statusNotice = res.message
                )
            }
        }
    }

    fun downloadForOffline(includeAudio: Boolean = false) {
        val book = _uiState.value.book ?: return
        if (_uiState.value.isDownloadingOffline) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingOffline = true,
                    offlineProgress = 0.02f,
                    offlineStatusLabel = "Starting offline download…"
                )
            }
            offlineDownloadManager.downloadBookForOffline(
                book = book,
                includeAudio = includeAudio,
                onProgress = { pct, label ->
                    _uiState.update { cur ->
                        cur.copy(offlineProgress = pct, offlineStatusLabel = label)
                    }
                }
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isDownloadingOffline = false,
                        offlineProgress = 1f,
                        offlineStatusLabel = null,
                        statusNotice = if (includeAudio) {
                            "Audiobook saved for offline listening"
                        } else {
                            "Book saved for offline reading"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloadingOffline = false,
                        offlineProgress = 0f,
                        offlineStatusLabel = null,
                        statusNotice = err.message ?: "Offline download failed."
                    )
                }
            }
        }
    }

    fun removeOfflineDownload() {
        viewModelScope.launch {
            offlineDownloadManager.removeOfflineDownload(bookId)
            _uiState.update {
                it.copy(statusNotice = "Removed offline copy")
            }
        }
    }

    fun removeFromReadingAndLibrary() {
        viewModelScope.launch {
            val activeLoan = _uiState.value.activeLoan ?: iaSessionManager.getActiveLoan(bookId)
            if (activeLoan != null) {
                runCatching {
                    iaSessionManager.returnBook(identifier = activeLoan.itemId, bookId = bookId)
                }
            }
            libraryRepository.removeFromLibrary(bookId)
            _uiState.update {
                it.copy(
                    activeLoan = null,
                    statusNotice = if (activeLoan != null) {
                        "Removed from your library & returned loan"
                    } else {
                        "Removed from your reading list"
                    }
                )
            }
        }
    }

    fun consumeStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun toggleShelf() {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            libraryRepository.toggleShelf(book)
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
