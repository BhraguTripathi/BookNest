package com.booknest.android.feature.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.core.ui.theme.ReaderTone
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookChapter
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.DictionaryEntry
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.ParsedBookText
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.ReadingBookmark
import com.booknest.android.data.model.ReadingHighlight
import com.booknest.android.data.repository.BookCatalogRepository
import com.booknest.android.data.repository.BookContentRepository
import com.booknest.android.data.repository.DictionaryRepository
import com.booknest.android.data.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DictionaryPopupState(
    val word: String,
    val paragraph: BookParagraph,
    val isLoading: Boolean = true,
    val entry: DictionaryEntry? = null
)

data class ReaderUiState(
    val book: Book? = null,
    val mode: ReaderMode = ReaderMode.TEXT,
    val isLoading: Boolean = true,
    val loadingMessage: String = "Opening the book...",
    val errorMessage: String? = null,
    val canFallbackToScan: Boolean = false,
    val parsedText: ParsedBookText? = null,
    val scanManifest: IiifManifest? = null,
    val currentChapterIndex: Int = 0,
    val currentChapterPage: Int = 0,
    val totalPagesInChapter: Int = 1,
    val currentScanPage: Int = 0,
    val bookProgressPct: Float = 0f,
    val prefs: ReaderPreferences = ReaderPreferences(),
    val highlights: List<ReadingHighlight> = emptyList(),
    val bookmarks: List<ReadingBookmark> = emptyList(),
    val dictionaryPopup: DictionaryPopupState? = null,
    val highlightEditorParagraph: BookParagraph? = null
) {
    val currentChapter: BookChapter?
        get() = parsedText?.chapters?.getOrNull(currentChapterIndex)

    val isCurrentPositionBookmarked: Boolean
        get() = when (mode) {
            ReaderMode.TEXT -> bookmarks.any { it.mode == ReaderMode.TEXT && it.chapterIndex == currentChapterIndex }
            ReaderMode.SCAN -> bookmarks.any { it.mode == ReaderMode.SCAN && it.scanPage == currentScanPage }
        }
}

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: BookCatalogRepository,
    private val contentRepository: BookContentRepository,
    private val libraryRepository: LibraryRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle["bookId"])
    private val initialMode: ReaderMode = runCatching {
        ReaderMode.valueOf(savedStateHandle.get<String>("mode") ?: ReaderMode.TEXT.name)
    }.getOrDefault(ReaderMode.TEXT)

    private val _uiState = MutableStateFlow(ReaderUiState(mode = initialMode))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var sessionStartMs: Long = System.currentTimeMillis()
    private var initialProgress: Float = 0f
    private var pagesTurned: Int = 0

    init {
        viewModelScope.launch {
            prefsRepo.readerPreferences.collect { prefs ->
                _uiState.update { it.copy(prefs = prefs) }
            }
        }
        viewModelScope.launch {
            libraryRepository.observeHighlights(bookId).collect { list ->
                _uiState.update { it.copy(highlights = list) }
            }
        }
        viewModelScope.launch {
            libraryRepository.observeBookmarks(bookId).collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
        loadContent(initialMode)
    }

    fun loadContent(mode: ReaderMode) {
        viewModelScope.launch {
            val book = catalogRepository.getBook(bookId)
            if (book == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Book metadata could not be loaded.")
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    book = book,
                    mode = mode,
                    isLoading = true,
                    errorMessage = null,
                    canFallbackToScan = mode == ReaderMode.TEXT && !book.scanId.isNullOrBlank(),
                    loadingMessage = if (mode == ReaderMode.SCAN) {
                        "Fetching original printed pages from Internet Archive..."
                    } else {
                        "Loading clean proofread text from Project Gutenberg..."
                    }
                )
            }

            val savedEntry = libraryRepository.observeLibraryEntry(bookId).first()
            sessionStartMs = System.currentTimeMillis()
            initialProgress = savedEntry?.progressPct ?: 0f

            if (mode == ReaderMode.TEXT) {
                runCatching { contentRepository.loadGutenbergText(book) }
                    .onSuccess { parsed ->
                        val startCh = (savedEntry?.chapterIndex ?: 0).coerceIn(0, parsed.chapters.lastIndex)
                        val ch = parsed.chapters[startCh]
                        val pct = (ch.startFraction + ch.shareFraction * (savedEntry?.chapterFrac ?: 0f)).coerceIn(0f, 1f)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                parsedText = parsed,
                                currentChapterIndex = startCh,
                                bookProgressPct = pct
                            )
                        }
                        persistProgress()
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Could not load clean text for this book."
                            )
                        }
                    }
            } else {
                runCatching { contentRepository.loadIiifManifest(book) }
                    .onSuccess { manifest ->
                        val startPage = (savedEntry?.scanPage ?: 0).coerceIn(0, manifest.pages.lastIndex)
                        val pct = ((startPage + 1).toFloat() / manifest.pages.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                scanManifest = manifest,
                                currentScanPage = startPage,
                                bookProgressPct = pct
                            )
                        }
                        persistProgress()
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Could not load scanned pages."
                            )
                        }
                    }
            }
        }
    }

    fun onChapterPageChanged(pageIndex: Int, totalPages: Int) {
        val st = _uiState.value
        val ch = st.currentChapter ?: return
        val safeTotal = totalPages.coerceAtLeast(1)
        val safePage = pageIndex.coerceIn(0, safeTotal - 1)
        if (safePage != st.currentChapterPage) pagesTurned++

        val chapterFrac = (safePage + 1).toFloat() / safeTotal.toFloat()
        val overall = (ch.startFraction + ch.shareFraction * chapterFrac).coerceIn(0f, 1f)
        _uiState.update {
            it.copy(
                currentChapterPage = safePage,
                totalPagesInChapter = safeTotal,
                bookProgressPct = overall
            )
        }
        persistProgress()
    }

    fun goToChapter(chapterIndex: Int) {
        val parsed = _uiState.value.parsedText ?: return
        val clamped = chapterIndex.coerceIn(0, parsed.chapters.lastIndex)
        val ch = parsed.chapters[clamped]
        pagesTurned++
        _uiState.update {
            it.copy(
                currentChapterIndex = clamped,
                currentChapterPage = 0,
                bookProgressPct = ch.startFraction.coerceIn(0f, 1f)
            )
        }
        persistProgress()
    }

    fun nextChapter(): Boolean {
        val parsed = _uiState.value.parsedText ?: return false
        val next = _uiState.value.currentChapterIndex + 1
        if (next > parsed.chapters.lastIndex) return false
        goToChapter(next)
        return true
    }

    fun previousChapter(): Boolean {
        val prev = _uiState.value.currentChapterIndex - 1
        if (prev < 0) return false
        goToChapter(prev)
        return true
    }

    fun onScanPageChanged(pageIndex: Int) {
        val manifest = _uiState.value.scanManifest ?: return
        val clamped = pageIndex.coerceIn(0, manifest.pages.lastIndex)
        if (clamped != _uiState.value.currentScanPage) pagesTurned++
        val pct = ((clamped + 1).toFloat() / manifest.pages.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        _uiState.update {
            it.copy(currentScanPage = clamped, bookProgressPct = pct)
        }
        persistProgress()
    }

    fun scrubToFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val st = _uiState.value
        if (st.mode == ReaderMode.SCAN) {
            val pages = st.scanManifest?.pages?.size ?: return
            onScanPageChanged(((pages - 1) * clamped).toInt())
        } else {
            val chapters = st.parsedText?.chapters ?: return
            val target = chapters.lastOrNull { it.startFraction <= clamped } ?: chapters.first()
            goToChapter(target.index)
        }
    }

    fun lookupWord(word: String, paragraph: BookParagraph) {
        val cleaned = DictionaryRepository.cleanWord(word)
        if (cleaned.length < 2) return
        _uiState.update {
            it.copy(dictionaryPopup = DictionaryPopupState(word = cleaned, paragraph = paragraph, isLoading = true))
        }
        viewModelScope.launch {
            val entry = dictionaryRepository.lookup(cleaned)
            _uiState.update { cur ->
                if (cur.dictionaryPopup?.word == cleaned) {
                    cur.copy(dictionaryPopup = cur.dictionaryPopup.copy(isLoading = false, entry = entry))
                } else cur
            }
        }
    }

    fun dismissDictionary() {
        _uiState.update { it.copy(dictionaryPopup = null) }
    }

    fun openHighlightEditor(paragraph: BookParagraph) {
        _uiState.update { it.copy(dictionaryPopup = null, highlightEditorParagraph = paragraph) }
    }

    fun dismissHighlightEditor() {
        _uiState.update { it.copy(highlightEditorParagraph = null) }
    }

    fun saveHighlight(paragraph: BookParagraph, colorKey: String, note: String) {
        val book = _uiState.value.book ?: return
        val chapterIdx = _uiState.value.currentChapterIndex
        viewModelScope.launch {
            libraryRepository.saveHighlight(
                book = book,
                chapterIndex = chapterIdx,
                paragraphIndex = paragraph.index,
                selectedText = paragraph.text.take(280),
                colorKey = colorKey,
                note = note
            )
            _uiState.update { it.copy(highlightEditorParagraph = null) }
        }
    }

    fun deleteHighlight(id: String) {
        viewModelScope.launch { libraryRepository.deleteHighlight(id) }
    }

    fun toggleBookmark() {
        val st = _uiState.value
        val book = st.book ?: return
        viewModelScope.launch {
            if (st.mode == ReaderMode.TEXT) {
                val existing = st.bookmarks.firstOrNull {
                    it.mode == ReaderMode.TEXT && it.chapterIndex == st.currentChapterIndex
                }
                if (existing != null) {
                    libraryRepository.deleteBookmark(existing.id)
                } else {
                    val label = st.currentChapter?.let { ch ->
                        listOfNotNull(ch.label, ch.subtitle).joinToString(" · ")
                    } ?: "Chapter ${st.currentChapterIndex + 1}"
                    libraryRepository.saveBookmark(
                        book = book,
                        mode = ReaderMode.TEXT,
                        chapterIndex = st.currentChapterIndex,
                        paragraphIndex = 0,
                        scanPage = 0,
                        label = label
                    )
                }
            } else {
                val existing = st.bookmarks.firstOrNull {
                    it.mode == ReaderMode.SCAN && it.scanPage == st.currentScanPage
                }
                if (existing != null) {
                    libraryRepository.deleteBookmark(existing.id)
                } else {
                    libraryRepository.saveBookmark(
                        book = book,
                        mode = ReaderMode.SCAN,
                        chapterIndex = 0,
                        paragraphIndex = 0,
                        scanPage = st.currentScanPage,
                        label = "Page ${st.currentScanPage + 1}"
                    )
                }
            }
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { libraryRepository.deleteBookmark(id) }
    }

    fun setTone(tone: ReaderTone) {
        viewModelScope.launch { prefsRepo.updateReaderPreferences { it.copy(tone = tone) } }
    }

    fun setFontSize(sizeSp: Int) {
        viewModelScope.launch { prefsRepo.updateReaderPreferences { it.copy(fontSizeSp = sizeSp) } }
    }

    fun setFontFace(face: ReaderFontFace) {
        viewModelScope.launch { prefsRepo.updateReaderPreferences { it.copy(fontFace = face) } }
    }

    fun setScrollMode(scroll: Boolean) {
        viewModelScope.launch { prefsRepo.updateReaderPreferences { it.copy(scrollMode = scroll) } }
    }

    fun finishReadingSession() {
        val st = _uiState.value
        val book = st.book ?: return
        val endedAt = System.currentTimeMillis()
        val seconds = ((endedAt - sessionStartMs) / 1000L).coerceAtLeast(0L)
        viewModelScope.launch {
            libraryRepository.recordReadingSession(
                book = book,
                mode = st.mode,
                startedAtMs = sessionStartMs,
                endedAtMs = endedAt,
                activeSeconds = seconds,
                fromProgress = initialProgress,
                toProgress = st.bookProgressPct,
                pagesTurned = pagesTurned
            )
        }
    }

    private fun persistProgress() {
        val st = _uiState.value
        val book = st.book ?: return
        val chapterTitle = if (st.mode == ReaderMode.TEXT) {
            st.currentChapter?.let { ch ->
                listOfNotNull(ch.label, ch.subtitle).joinToString(" · ")
            }
        } else {
            "Page ${st.currentScanPage + 1}"
        }
        val frac = (st.currentChapterPage + 1).toFloat() / st.totalPagesInChapter.coerceAtLeast(1)
        viewModelScope.launch {
            libraryRepository.updateReadingProgress(
                book = book,
                mode = st.mode,
                progressPct = st.bookProgressPct,
                chapterIndex = st.currentChapterIndex,
                chapterFrac = frac,
                scanPage = st.currentScanPage,
                chapterTitle = chapterTitle
            )
        }
    }

    override fun onCleared() {
        finishReadingSession()
        super.onCleared()
    }
}
