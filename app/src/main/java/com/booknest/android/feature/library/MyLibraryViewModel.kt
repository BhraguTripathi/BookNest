package com.booknest.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.catalog.CuratedCatalog
import com.booknest.android.data.local.LibraryEntryEntity
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.LibraryBookItem
import com.booknest.android.data.model.ReadingStatus
import com.booknest.android.data.repository.ActiveLoan
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MyLibraryUiState(
    val selectedTab: Int = 0, // 0 = Reading, 1 = Saved, 2 = Finished
    val tidyMode: Boolean = false,
    val continueReading: LibraryBookItem? = null,
    val readingBooks: List<LibraryBookItem> = emptyList(),
    val savedBooks: List<LibraryBookItem> = emptyList(),
    val finishedBooks: List<LibraryBookItem> = emptyList(),
    val activeLoans: Map<String, ActiveLoan> = emptyMap(),
    val suggestedClassics: List<Book> = CuratedCatalog.classics.take(6),
    val lastRemovedEntry: LibraryEntryEntity? = null
) {
    val activeList: List<LibraryBookItem>
        get() = when (selectedTab) {
            0 -> readingBooks
            1 -> savedBooks
            else -> finishedBooks
        }
}

@HiltViewModel
class MyLibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val iaSessionManager: InternetArchiveSessionManager
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow(0)
    private val tidyModeFlow = MutableStateFlow(false)
    private val removedEntryFlow = MutableStateFlow<LibraryEntryEntity?>(null)

    init {
        viewModelScope.launch {
            runCatching { iaSessionManager.processExpiredLoans() }
        }
    }

    val uiState: StateFlow<MyLibraryUiState> = combine(
        libraryRepository.observeLibraryItems(),
        iaSessionManager.activeLoans,
        selectedTabFlow,
        tidyModeFlow,
        removedEntryFlow
    ) { items, loans, tab, tidy, removed ->
        val reading = items.filter { it.status == ReadingStatus.READING }
        val saved = items.filter { it.onShelf && it.status != ReadingStatus.FINISHED }
        val finished = items.filter { it.status == ReadingStatus.FINISHED }
        val inLibraryIds = items.map { it.book.id }.toSet()
        val liveLoans = loans.filterValues { !it.isExpired() }

        MyLibraryUiState(
            selectedTab = tab,
            tidyMode = tidy,
            continueReading = reading.firstOrNull(),
            readingBooks = reading,
            savedBooks = saved,
            finishedBooks = finished,
            activeLoans = liveLoans,
            suggestedClassics = CuratedCatalog.classics.filterNot { it.id in inLibraryIds }.take(6),
            lastRemovedEntry = removed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MyLibraryUiState()
    )

    fun selectTab(index: Int) {
        selectedTabFlow.value = index.coerceIn(0, 2)
    }

    fun toggleTidyMode() {
        tidyModeFlow.value = !tidyModeFlow.value
    }

    fun removeBook(bookId: String) {
        viewModelScope.launch {
            val activeLoan = iaSessionManager.getActiveLoan(bookId)
            if (activeLoan != null) {
                runCatching {
                    iaSessionManager.returnBook(identifier = activeLoan.itemId, bookId = bookId)
                }
            }
            val prev = libraryRepository.removeFromLibrary(bookId)
            removedEntryFlow.value = prev
        }
    }

    fun undoRemove() {
        val entry = removedEntryFlow.value ?: return
        viewModelScope.launch {
            libraryRepository.restoreLibraryEntry(entry)
            removedEntryFlow.value = null
        }
    }

    fun clearUndo() {
        removedEntryFlow.value = null
    }
}
