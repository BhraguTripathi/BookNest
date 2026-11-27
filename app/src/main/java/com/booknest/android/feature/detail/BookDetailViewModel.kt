package com.booknest.android.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.SourceToggles
import com.booknest.android.data.repository.BookCatalogRepository
import com.booknest.android.data.repository.BookContentRepository
import com.booknest.android.data.repository.LibraryRepository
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
    val progressPct: Float = 0f,
    val totalReadSeconds: Long = 0L,
    val sessionsCount: Int = 0,
    val highlightsCount: Int = 0,
    val bookmarksCount: Int = 0,
    val epubUrl: String? = null,
    val borrowUrl: String? = null,
    val sources: SourceToggles = SourceToggles(),
    val relatedBooks: List<Book> = emptyList()
)

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: BookCatalogRepository,
    private val contentRepository: BookContentRepository,
    private val libraryRepository: LibraryRepository,
    private val prefs: PreferencesRepository
) : ViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle["bookId"])

    private val _uiState = MutableStateFlow(BookDetailUiState())
    val uiState: StateFlow<BookDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = catalogRepository.getBook(bookId)
            _uiState.update {
                it.copy(
                    book = loaded,
                    isLoading = false,
                    description = loaded?.blurb,
                    borrowUrl = loaded?.let { b -> contentRepository.borrowUrlForBook(b) }
                )
            }

            if (loaded != null) {
                launch {
                    val desc = catalogRepository.fetchWorkDescription(loaded)
                    if (!desc.isNullOrBlank()) {
                        _uiState.update { it.copy(description = desc) }
                    }
                }
                if (loaded.kind != BookKind.TEXTBOOK) {
                    launch {
                        val epub = contentRepository.resolveEpubDownloadUrl(loaded)
                        _uiState.update { it.copy(epubUrl = epub) }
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
                _uiState.update {
                    it.copy(
                        onShelf = entry?.onShelf == true,
                        progressPct = entry?.progressPct ?: 0f,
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

    fun toggleShelf() {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            libraryRepository.toggleShelf(book)
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
