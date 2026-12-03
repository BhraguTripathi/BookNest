package com.booknest.android.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.data.catalog.CuratedCatalog
import com.booknest.android.data.catalog.OpenStaxCatalog
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.AuthorSpotlight
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.LibraryBookItem
import com.booknest.android.data.model.ReadingStatus
import com.booknest.android.data.model.SourceToggles
import com.booknest.android.data.model.UserProfile
import com.booknest.android.data.repository.ActiveLoan
import com.booknest.android.data.repository.AuthRepository
import com.booknest.android.data.repository.BookCatalogRepository
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class HomeShelfRow(
    val title: String,
    val subjectQuery: String,
    val books: List<Book>
)

data class HomeUiState(
    val userName: String = "Reader",
    val greeting: String = "Good morning",
    val activeReading: LibraryBookItem? = null,
    val activeReadingLoan: ActiveLoan? = null,
    val bookOfTheDay: Book = CuratedCatalog.bookOfTheDay(),
    val booksForYou: List<Book> = CuratedCatalog.classics.take(10),
    val topAuthors: List<AuthorSpotlight> = CuratedCatalog.topAuthors,
    val textbooks: List<Book> = OpenStaxCatalog.textbooks.take(8),
    val showTextbooks: Boolean = true,
    val extraShelves: List<HomeShelfRow> = emptyList(),
    val progressByBookId: Map<String, Float> = emptyMap(),
    val savedBookIds: Set<String> = emptySet()
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepository: BookCatalogRepository,
    private val libraryRepository: LibraryRepository,
    private val iaSessionManager: InternetArchiveSessionManager,
    authRepository: AuthRepository,
    prefs: PreferencesRepository
) : ViewModel() {

    private val extraShelvesFlow = MutableStateFlow<List<HomeShelfRow>>(
        listOf(
            HomeShelfRow(
                title = "Mystery & Detective",
                subjectQuery = "detective and mystery stories",
                books = CuratedCatalog.classics.filter { it.genre == "Mystery" || it.genre == "Horror" }
            ),
            HomeShelfRow(
                title = "Sci-Fi & Adventure",
                subjectQuery = "science fiction",
                books = CuratedCatalog.classics.filter { it.genre == "Sci-Fi" || it.genre == "Adventure" }
            ),
            HomeShelfRow(
                title = "Philosophy & History",
                subjectQuery = "philosophy",
                books = CuratedCatalog.classics.filter { it.genre == "Philosophy" || it.genre == "History" }
            )
        )
    )

    val uiState: StateFlow<HomeUiState> = combine(
        authRepository.activeProfile,
        libraryRepository.observeLibraryItems(),
        prefs.sourceToggles,
        extraShelvesFlow,
        iaSessionManager.activeLoans
    ) { profile: UserProfile?, library: List<LibraryBookItem>, sources: SourceToggles, shelves: List<HomeShelfRow>, loans: Map<String, ActiveLoan> ->
        val active = library.firstOrNull { it.status == ReadingStatus.READING }
        val activeLoan = active?.let { loans[it.book.id] }?.takeUnless { it.isExpired() }
        val progressMap = library.associate { it.book.id to it.progressPct }
        val savedIds = library.filter { it.onShelf }.map { it.book.id }.toSet()

        HomeUiState(
            userName = profile?.name?.split(" ")?.firstOrNull()?.ifBlank { "Reader" } ?: "Reader",
            greeting = timeOfDayGreeting(),
            activeReading = active,
            activeReadingLoan = activeLoan,
            bookOfTheDay = CuratedCatalog.bookOfTheDay(),
            booksForYou = CuratedCatalog.classics.take(12),
            topAuthors = CuratedCatalog.topAuthors,
            textbooks = OpenStaxCatalog.textbooks.take(10),
            showTextbooks = sources.openstax,
            extraShelves = shelves,
            progressByBookId = progressMap,
            savedBookIds = savedIds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(greeting = timeOfDayGreeting())
    )

    init {
        viewModelScope.launch {
            runCatching { iaSessionManager.processExpiredLoans() }
            catalogRepository.ensureCuratedSeeded()
            // Quietly enrich shelves with fresh Open Library hits if online
            runCatching {
                val mystery = catalogRepository.booksBySubject("detective and mystery stories", limit = 10)
                val scifi = catalogRepository.booksBySubject("science fiction", limit = 10)
                val philosophy = catalogRepository.booksBySubject("philosophy", limit = 10)
                extraShelvesFlow.value = listOf(
                    HomeShelfRow("Mystery & Detective", "detective and mystery stories", mystery.ifEmpty { CuratedCatalog.classics.take(6) }),
                    HomeShelfRow("Sci-Fi & Adventure", "science fiction", scifi.ifEmpty { CuratedCatalog.classics.take(6) }),
                    HomeShelfRow("Philosophy & History", "philosophy", philosophy.ifEmpty { CuratedCatalog.classics.take(6) })
                )
            }
        }
    }

    fun removeActiveReading(bookId: String) {
        viewModelScope.launch {
            val loan = iaSessionManager.getActiveLoan(bookId)
            if (loan != null) {
                runCatching { iaSessionManager.returnBook(identifier = loan.itemId, bookId = bookId) }
            }
            libraryRepository.removeFromLibrary(bookId)
        }
    }

    private fun timeOfDayGreeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Happy reading"
    }
}
