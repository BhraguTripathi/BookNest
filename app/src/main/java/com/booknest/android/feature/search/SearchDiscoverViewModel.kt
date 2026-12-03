package com.booknest.android.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.catalog.CuratedCatalog
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.GenreShelf
import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.model.SearchSort
import com.booknest.android.data.model.SourceToggles
import com.booknest.android.data.repository.BookCatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchDiscoverUiState(
    val query: String = "",
    val authorFilter: String = "",
    val selectedMode: SearchFilterMode = SearchFilterMode.ALL,
    val selectedGenre: GenreShelf? = null,
    val selectedEra: SearchEra = SearchEra.ANY,
    val selectedSort: SearchSort = SearchSort.MOST_READ,
    val selectedLanguage: BookLanguage = BookLanguage.ENGLISH,
    val genres: List<GenreShelf> = CuratedCatalog.genres,
    val books: List<Book> = CuratedCatalog.classics,
    val totalCount: Int = CuratedCatalog.classics.size,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = true,
    val currentPage: Int = 1,
    val errorMessage: String? = null,
    val sources: SourceToggles = SourceToggles()
)

@HiltViewModel
class SearchDiscoverViewModel @Inject constructor(
    private val catalogRepository: BookCatalogRepository,
    private val prefs: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchDiscoverUiState())
    val uiState: StateFlow<SearchDiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            prefs.sourceToggles.collect { toggles ->
                _uiState.update { it.copy(sources = toggles) }
            }
        }
        viewModelScope.launch {
            var initialized = false
            prefs.preferredLanguage.collect { lang ->
                val changed = _uiState.value.selectedLanguage != lang
                _uiState.update { it.copy(selectedLanguage = lang) }
                if (!initialized || changed) {
                    initialized = true
                    runSearch(resetPage = true, debounceMs = 0L)
                }
            }
        }
    }

    fun applyExternalPreset(
        mode: SearchFilterMode? = null,
        subject: String? = null,
        author: String? = null,
        query: String? = null
    ) {
        val matchedGenre = subject?.takeIf { it.isNotBlank() }?.let { sub ->
            CuratedCatalog.genres.firstOrNull {
                it.querySubject.equals(sub, ignoreCase = true) ||
                    it.label.equals(sub, ignoreCase = true)
            } ?: GenreShelf(sub.lowercase(), sub.replaceFirstChar { it.uppercase() }, sub)
        }
        _uiState.update {
            it.copy(
                query = query ?: it.query,
                authorFilter = author ?: "",
                selectedMode = mode ?: it.selectedMode,
                selectedGenre = if (subject != null) matchedGenre else it.selectedGenre,
                selectedSort = if (!query.isNullOrBlank() || !author.isNullOrBlank()) SearchSort.RELEVANCE else SearchSort.MOST_READ
            )
        }
        runSearch(resetPage = true, debounceMs = 0L)
    }

    fun onQueryChange(value: String) {
        _uiState.update {
            it.copy(
                query = value,
                selectedSort = if (value.isNotBlank()) SearchSort.RELEVANCE else SearchSort.MOST_READ
            )
        }
        runSearch(resetPage = true, debounceMs = 300L)
    }

    fun clearAuthorFilter() {
        _uiState.update { it.copy(authorFilter = "") }
        runSearch(resetPage = true, debounceMs = 0L)
    }

    fun selectMode(mode: SearchFilterMode) {
        _uiState.update { it.copy(selectedMode = mode) }
        runSearch(resetPage = true, debounceMs = 0L)
    }

    fun toggleGenre(genre: GenreShelf) {
        _uiState.update {
            val next = if (it.selectedGenre?.key == genre.key) null else genre
            it.copy(selectedGenre = next)
        }
        runSearch(resetPage = true, debounceMs = 0L)
    }

    fun updateAdvancedFilters(era: SearchEra, sort: SearchSort, language: BookLanguage) {
        _uiState.update {
            it.copy(selectedEra = era, selectedSort = sort, selectedLanguage = language)
        }
        viewModelScope.launch {
            prefs.setPreferredLanguage(language)
        }
        runSearch(resetPage = true, debounceMs = 0L)
    }

    fun loadMore() {
        val st = _uiState.value
        if (st.isLoading || st.isLoadingMore || !st.canLoadMore) return
        if (st.selectedMode == SearchFilterMode.TEXTBOOKS) return
        runSearch(resetPage = false, debounceMs = 0L)
    }

    private fun runSearch(resetPage: Boolean, debounceMs: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val st = _uiState.value
            val nextPage = if (resetPage) 1 else st.currentPage + 1
            val sources = prefs.sourceToggles.first()

            _uiState.update {
                if (resetPage) it.copy(isLoading = true, errorMessage = null)
                else it.copy(isLoadingMore = true, errorMessage = null)
            }

            runCatching {
                catalogRepository.search(
                    query = st.query,
                    subject = st.selectedGenre?.querySubject.orEmpty(),
                    author = st.authorFilter,
                    mode = st.selectedMode,
                    era = st.selectedEra,
                    sort = st.selectedSort,
                    language = st.selectedLanguage,
                    includeOpenStax = sources.openstax,
                    includeLending = sources.lending,
                    page = nextPage,
                    limit = 24
                )
            }.onSuccess { result ->
                _uiState.update { current ->
                    val merged = if (resetPage) result.books else (current.books + result.books).distinctBy { it.id }
                    val more = result.books.isNotEmpty() &&
                        merged.size < result.totalCount &&
                        current.selectedMode != SearchFilterMode.TEXTBOOKS
                    current.copy(
                        books = merged,
                        totalCount = result.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        currentPage = nextPage,
                        canLoadMore = more,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { current ->
                    val fallback = if (resetPage && current.query.isBlank() && current.authorFilter.isBlank()) {
                        CuratedCatalog.classics
                    } else current.books
                    current.copy(
                        books = fallback,
                        isLoading = false,
                        isLoadingMore = false,
                        canLoadMore = false,
                        errorMessage = err.message ?: "Unable to reach Open Library right now."
                    )
                }
            }
        }
    }
}
