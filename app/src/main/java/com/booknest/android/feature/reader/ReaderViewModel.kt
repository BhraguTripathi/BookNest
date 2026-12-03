package com.booknest.android.feature.reader

import android.graphics.Bitmap
import android.util.LruCache
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.booknest.android.core.ui.theme.ReaderTone
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookChapter
import com.booknest.android.data.model.BookEditionOption
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.DictionaryEntry
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.ParsedBookText
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.ReadingBookmark
import com.booknest.android.data.model.ReadingHighlight
import com.booknest.android.data.repository.ActiveLoan
import com.booknest.android.data.repository.BookCatalogRepository
import com.booknest.android.data.repository.BookContentRepository
import com.booknest.android.data.repository.BorrowDuration
import com.booknest.android.data.repository.DictionaryRepository
import com.booknest.android.data.repository.InternetArchiveSession
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.LendingBookManifest
import com.booknest.android.data.repository.LibraryRepository
import com.booknest.android.data.repository.PageBitmapResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val downloadProgress: Float? = null,
    val errorMessage: String? = null,
    val canFallbackToScan: Boolean = false,
    val parsedText: ParsedBookText? = null,
    val scanManifest: IiifManifest? = null,
    val pdfDocument: PdfBookDocument? = null,
    val pdfPageCount: Int = 0,
    val lendingManifest: LendingBookManifest? = null,
    val lendingItemId: String? = null,
    val lendingGeneration: Int = 0,
    val currentLendingPage: Int = 0,
    val useProtectedEmbed: Boolean = false,
    val lendingEmbedUrl: String? = null,
    val lendingEmbedReloadNonce: Int = 0,
    val iaSession: InternetArchiveSession = InternetArchiveSession(),
    val activeLoan: ActiveLoan? = null,
    val isBorrowActionRunning: Boolean = false,
    val isLendingBookBorrowed: Boolean = false,
    val showBorrowDurationPrompt: Boolean = false,
    val lendingBannerMessage: String? = null,
    val currentChapterIndex: Int = 0,
    val currentChapterPage: Int = 0,
    val totalPagesInChapter: Int = 1,
    val openChapterAtEnd: Boolean = false,
    val currentScanPage: Int = 0,
    val currentPdfPage: Int = 0,
    val bookProgressPct: Float = 0f,
    val prefs: ReaderPreferences = ReaderPreferences(),
    val highlights: List<ReadingHighlight> = emptyList(),
    val bookmarks: List<ReadingBookmark> = emptyList(),
    val dictionaryPopup: DictionaryPopupState? = null,
    val highlightEditorParagraph: BookParagraph? = null,
    val showEditionPicker: Boolean = false,
    val isLoadingEditions: Boolean = false,
    val availableEditions: List<BookEditionOption> = emptyList()
) {
    val currentChapter: BookChapter?
        get() = parsedText?.chapters?.getOrNull(currentChapterIndex)

    val isCurrentPositionBookmarked: Boolean
        get() = when (mode) {
            ReaderMode.TEXT -> bookmarks.any { it.mode == ReaderMode.TEXT && it.chapterIndex == currentChapterIndex }
            ReaderMode.SCAN -> bookmarks.any { it.mode == ReaderMode.SCAN && it.scanPage == currentScanPage }
            ReaderMode.PDF -> bookmarks.any { it.mode == ReaderMode.PDF && it.scanPage == currentPdfPage }
            ReaderMode.LENDING -> bookmarks.any { it.mode == ReaderMode.LENDING && it.scanPage == currentLendingPage }
        }
}

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: BookCatalogRepository,
    private val contentRepository: BookContentRepository,
    private val libraryRepository: LibraryRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val prefsRepo: PreferencesRepository,
    private val iaSessionManager: InternetArchiveSessionManager
) : ViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle["bookId"])
    private val initialMode: ReaderMode = runCatching {
        ReaderMode.valueOf(savedStateHandle.get<String>("mode") ?: ReaderMode.TEXT.name)
    }.getOrDefault(ReaderMode.TEXT)

    private val _uiState = MutableStateFlow(
        ReaderUiState(
            mode = initialMode,
            iaSession = iaSessionManager.sessionState.value
        )
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    // Strictly RAM-only cache for un-obfuscated lending session pages (never persisted to disk)
    private val lendingBitmapCache = LruCache<Int, Bitmap>(12)

    private var sessionStartMs: Long = System.currentTimeMillis()
    private var initialProgress: Float = 0f
    private var pagesTurned: Int = 0

    init {
        iaSessionManager.refreshSession()
        viewModelScope.launch {
            iaSessionManager.sessionState.collect { session ->
                _uiState.update { it.copy(iaSession = session) }
            }
        }
        viewModelScope.launch {
            iaSessionManager.observeLoanForBook(bookId).collect { loan ->
                _uiState.update { cur ->
                    val active = loan?.takeUnless { it.isExpired() }
                    cur.copy(
                        activeLoan = active,
                        isLendingBookBorrowed = cur.isLendingBookBorrowed || active != null
                    )
                }
            }
        }
        // Periodically check loan expiry while reading so expired loans auto-return promptly
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val expired = runCatching { iaSessionManager.processExpiredLoans() }.getOrDefault(emptyList())
                if (expired.any { it.bookId == bookId }) {
                    handleLoanAutoReturned()
                }
            }
        }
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

    fun loadContent(requestedMode: ReaderMode) {
        viewModelScope.launch {
            val book = catalogRepository.getBook(bookId)
            if (book == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Book metadata could not be loaded.")
                }
                return@launch
            }

            val mode = when {
                book.kind == BookKind.TEXTBOOK -> ReaderMode.PDF
                book.access == BookAccess.BORROWABLE && book.gutId.isNullOrBlank() && requestedMode != ReaderMode.SCAN ->
                    ReaderMode.LENDING
                else -> requestedMode
            }

            _uiState.value.pdfDocument?.close()
            lendingBitmapCache.evictAll()
            _uiState.update {
                it.copy(
                    book = book,
                    mode = mode,
                    isLoading = true,
                    downloadProgress = if (mode == ReaderMode.PDF) 0f else null,
                    errorMessage = null,
                    pdfDocument = null,
                    pdfPageCount = 0,
                    lendingManifest = null,
                    useProtectedEmbed = false,
                    lendingEmbedUrl = null,
                    showBorrowDurationPrompt = false,
                    canFallbackToScan = mode == ReaderMode.TEXT && !book.scanId.isNullOrBlank(),
                    loadingMessage = when (mode) {
                        ReaderMode.PDF -> "Opening textbook in BookNest..."
                        ReaderMode.SCAN -> "Fetching original printed pages from Internet Archive..."
                        ReaderMode.TEXT -> "Loading clean proofread text from Project Gutenberg..."
                        ReaderMode.LENDING -> "Opening book pages in BookNest..."
                    }
                )
            }

            val savedEntry = libraryRepository.observeLibraryEntry(bookId).first()
            val preferredLanguage = prefsRepo.preferredLanguage.first()
            sessionStartMs = System.currentTimeMillis()
            initialProgress = savedEntry?.progressPct ?: 0f

            when (mode) {
                ReaderMode.PDF -> loadPdfContent(book, savedEntry?.scanPage ?: 0)
                ReaderMode.LENDING -> loadLendingContent(book, savedEntry?.scanPage ?: 0, preferredLanguage)
                ReaderMode.TEXT -> {
                    runCatching { contentRepository.loadGutenbergText(book, preferredLanguage) }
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
                        .onFailure {
                            if (!book.scanId.isNullOrBlank()) {
                                _uiState.update {
                                    it.copy(
                                        mode = ReaderMode.SCAN,
                                        canFallbackToScan = false,
                                        loadingMessage = "Opening scanned printed pages in BookNest..."
                                    )
                                }
                                loadScanContent(book, savedEntry?.scanPage ?: 0, preferredLanguage)
                            } else {
                                loadLendingContent(book, savedEntry?.scanPage ?: 0, preferredLanguage)
                            }
                        }
                }

                ReaderMode.SCAN -> loadScanContent(book, savedEntry?.scanPage ?: 0, preferredLanguage)
            }
        }
    }

    private suspend fun loadLendingContent(
        book: Book,
        savedPage: Int,
        preferredLanguage: BookLanguage = BookLanguage.ENGLISH
    ) {
        // Auto-return any expired loans first
        runCatching { iaSessionManager.processExpiredLoans() }

        val itemId = contentRepository.resolveLendingItemId(book, preferredLanguage)
        if (itemId.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    mode = ReaderMode.LENDING,
                    errorMessage = "This book doesn't have a digitized Internet Archive lending edition yet."
                )
            }
            return
        }

        val session = iaSessionManager.refreshSession()
        val existingLoan = iaSessionManager.getActiveLoan(book.id)

        _uiState.update { it.copy(loadingMessage = "Preparing ${preferredLanguage.label} book pages…") }
        var activeItemId = itemId
        var manifestResult = runCatching { iaSessionManager.fetchLendingManifest(activeItemId) }

        // If this scan is print-disabled / preview-only on IA, check whether another edition
        // in the SAME preferred language is genuinely borrowable (inlibrary) before settling on preview.
        val initialManifest = manifestResult.getOrNull()
        if (initialManifest != null &&
            initialManifest.isPrintDisabledOnly &&
            !initialManifest.isFullyUnlocked &&
            !initialManifest.userHasBorrowed
        ) {
            val altItem = contentRepository.findAlternativeLendableEdition(
                book = book,
                excludeItemId = activeItemId,
                language = preferredLanguage
            )
            if (!altItem.isNullOrBlank()) {
                val altManifest = runCatching { iaSessionManager.fetchLendingManifest(altItem) }.getOrNull()
                if (altManifest != null && (!altManifest.isPrintDisabledOnly || altManifest.isFullyUnlocked)) {
                    activeItemId = altItem
                    manifestResult = Result.success(altManifest)
                }
            }
        }

        manifestResult
            .onSuccess { manifest ->
                val startPage = savedPage.coerceIn(0, manifest.pages.lastIndex)
                val pct = ((startPage + 1).toFloat() / manifest.totalPages.coerceAtLeast(1)).coerceIn(0f, 1f)
                val isPreviewOnly = manifest.isPrintDisabledOnly && !manifest.isFullyUnlocked && !manifest.userHasBorrowed
                val validLoan = existingLoan?.takeIf { !isPreviewOnly && it.itemId == activeItemId }
                val isBorrowed = !isPreviewOnly && (validLoan != null || manifest.userHasBorrowed || manifest.isFullyUnlocked)
                val needsProtectedEmbed = manifest.shouldProtectImages
                val embedUrl = InternetArchiveSessionManager.buildBareEmbedReaderUrl(activeItemId, startPage)
                val shouldAskDuration = !isPreviewOnly && !isBorrowed && !manifest.isFullyUnlocked
                val bannerMsg = when {
                    isPreviewOnly ->
                        "Limited preview on Internet Archive (${manifest.viewablePages} of ${manifest.totalPages} pages). Full borrowing for this title is restricted by the publisher."
                    validLoan != null ->
                        "Active loan · ${validLoan.remainingLabel()} (auto-returns)"
                    else -> null
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        downloadProgress = null,
                        errorMessage = null,
                        mode = ReaderMode.LENDING,
                        lendingItemId = activeItemId,
                        lendingManifest = manifest,
                        lendingGeneration = it.lendingGeneration + 1,
                        currentLendingPage = startPage,
                        useProtectedEmbed = needsProtectedEmbed,
                        lendingEmbedUrl = embedUrl,
                        iaSession = session,
                        activeLoan = validLoan,
                        isLendingBookBorrowed = isBorrowed,
                        showBorrowDurationPrompt = shouldAskDuration,
                        lendingBannerMessage = bannerMsg,
                        bookProgressPct = pct
                    )
                }
                persistProgress()
                if (!needsProtectedEmbed) {
                    prefetchAdjacentLendingPages(startPage)
                }
            }
            .onFailure {
                // Gracefully render official bare BookReader canvas instead of failing
                val startPage = savedPage.coerceAtLeast(0)
                val embedUrl = InternetArchiveSessionManager.buildBareEmbedReaderUrl(itemId, startPage)
                val isBorrowed = existingLoan != null
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        downloadProgress = null,
                        errorMessage = null,
                        mode = ReaderMode.LENDING,
                        lendingItemId = itemId,
                        lendingGeneration = it.lendingGeneration + 1,
                        currentLendingPage = startPage,
                        useProtectedEmbed = true,
                        lendingEmbedUrl = embedUrl,
                        iaSession = session,
                        activeLoan = existingLoan,
                        isLendingBookBorrowed = isBorrowed,
                        showBorrowDurationPrompt = !isBorrowed,
                        lendingBannerMessage = existingLoan?.let { loan ->
                            "Active loan · ${loan.remainingLabel()} (auto-returns)"
                        }
                    )
                }
                persistProgress()
            }
    }

    suspend fun loadLendingPageBitmap(pageIndex: Int): Bitmap? {
        lendingBitmapCache.get(pageIndex)?.let { return it }
        val st = _uiState.value
        val manifest = st.lendingManifest ?: return null
        val page = manifest.pages.getOrNull(pageIndex) ?: return null
        if (!page.viewable) return null

        return when (val result = iaSessionManager.fetchPageBitmap(page.imageUrl, manifest.itemId)) {
            is PageBitmapResult.Loaded -> {
                lendingBitmapCache.put(pageIndex, result.bitmap)
                result.bitmap
            }
            PageBitmapResult.AccessControlled -> {
                switchToProtectedEmbed()
                null
            }
            PageBitmapResult.Failed -> null
        }
    }

    private fun switchToProtectedEmbed() {
        _uiState.update { cur ->
            if (cur.useProtectedEmbed) cur
            else {
                val itemId = cur.lendingItemId ?: cur.lendingManifest?.itemId
                val embedUrl = itemId?.let {
                    InternetArchiveSessionManager.buildBareEmbedReaderUrl(it, cur.currentLendingPage)
                }
                cur.copy(
                    useProtectedEmbed = true,
                    lendingEmbedUrl = embedUrl ?: cur.lendingEmbedUrl,
                    lendingEmbedReloadNonce = cur.lendingEmbedReloadNonce + 1
                )
            }
        }
    }

    private fun prefetchAdjacentLendingPages(centerPage: Int) {
        val st = _uiState.value
        if (st.useProtectedEmbed) return
        val manifest = st.lendingManifest ?: return
        val candidates = listOf(centerPage + 1, centerPage + 2, centerPage - 1)
            .filter { it in manifest.pages.indices }
            .filter { manifest.pages[it].viewable && lendingBitmapCache.get(it) == null }

        if (candidates.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            for (idx in candidates) {
                if (_uiState.value.useProtectedEmbed) break
                if (lendingBitmapCache.get(idx) != null) continue
                val page = manifest.pages.getOrNull(idx) ?: continue
                if (!page.viewable) continue
                when (val result = iaSessionManager.fetchPageBitmap(page.imageUrl, manifest.itemId)) {
                    is PageBitmapResult.Loaded -> lendingBitmapCache.put(idx, result.bitmap)
                    PageBitmapResult.AccessControlled -> {
                        switchToProtectedEmbed()
                        break
                    }
                    PageBitmapResult.Failed -> Unit
                }
            }
        }
    }

    fun onLendingPageChanged(pageIndex: Int) {
        val manifest = _uiState.value.lendingManifest
        val totalPages = manifest?.totalPages?.coerceAtLeast(1)
            ?: _uiState.value.book?.pages?.coerceAtLeast(1)
            ?: 100
        val clamped = pageIndex.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        if (clamped != _uiState.value.currentLendingPage) pagesTurned++
        val pct = ((clamped + 1).toFloat() / totalPages.coerceAtLeast(1)).coerceIn(0f, 1f)
        _uiState.update {
            it.copy(currentLendingPage = clamped, bookProgressPct = pct)
        }
        persistProgress()
        prefetchAdjacentLendingPages(clamped)
    }

    private suspend fun loadScanContent(
        book: Book,
        savedScanPage: Int,
        preferredLanguage: BookLanguage = BookLanguage.ENGLISH
    ) {
        runCatching { contentRepository.loadIiifManifest(book, preferredLanguage) }
            .onSuccess { manifest ->
                val startPage = savedScanPage.coerceIn(0, manifest.pages.lastIndex)
                val pct = ((startPage + 1).toFloat() / manifest.pages.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mode = ReaderMode.SCAN,
                        scanManifest = manifest,
                        currentScanPage = startPage,
                        bookProgressPct = pct
                    )
                }
                persistProgress()
            }
            .onFailure {
                loadLendingContent(book, savedScanPage, preferredLanguage)
            }
    }

    private suspend fun loadPdfContent(book: Book, savedPage: Int) {
        runCatching {
            val file = contentRepository.loadPdfFile(book) { progress ->
                val pct = (progress * 100f).toInt().coerceIn(0, 100)
                _uiState.update {
                    it.copy(
                        downloadProgress = progress,
                        loadingMessage = if (pct in 1..99) {
                            "Loading textbook in BookNest... $pct%"
                        } else {
                            "Preparing textbook pages..."
                        }
                    )
                }
            }
            withContext(Dispatchers.IO) {
                PdfBookDocument(file)
            }
        }.onSuccess { document ->
            if (document.pageCount <= 0) {
                document.close()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        downloadProgress = null,
                        errorMessage = "This PDF textbook has no readable pages."
                    )
                }
                return
            }
            val startPage = savedPage.coerceIn(0, document.pageCount - 1)
            val pct = ((startPage + 1).toFloat() / document.pageCount.coerceAtLeast(1)).coerceIn(0f, 1f)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    downloadProgress = null,
                    mode = ReaderMode.PDF,
                    pdfDocument = document,
                    pdfPageCount = document.pageCount,
                    currentPdfPage = startPage,
                    bookProgressPct = pct
                )
            }
            persistProgress()
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isLoading = false,
                    downloadProgress = null,
                    errorMessage = err.message ?: "Could not open this textbook in BookNest."
                )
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

    fun goToChapter(chapterIndex: Int, openAtEnd: Boolean = false) {
        val parsed = _uiState.value.parsedText ?: return
        val clamped = chapterIndex.coerceIn(0, parsed.chapters.lastIndex)
        val ch = parsed.chapters[clamped]
        pagesTurned++
        _uiState.update {
            it.copy(
                currentChapterIndex = clamped,
                currentChapterPage = 0,
                openChapterAtEnd = openAtEnd,
                bookProgressPct = ch.startFraction.coerceIn(0f, 1f)
            )
        }
        persistProgress()
    }

    fun consumeOpenChapterAtEnd() {
        _uiState.update { it.copy(openChapterAtEnd = false) }
    }

    fun nextChapter(): Boolean {
        val parsed = _uiState.value.parsedText ?: return false
        val next = _uiState.value.currentChapterIndex + 1
        if (next > parsed.chapters.lastIndex) return false
        goToChapter(next, openAtEnd = false)
        return true
    }

    fun previousChapter(openAtEnd: Boolean = false): Boolean {
        val prev = _uiState.value.currentChapterIndex - 1
        if (prev < 0) return false
        goToChapter(prev, openAtEnd = openAtEnd)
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

    fun onPdfPageChanged(pageIndex: Int) {
        val total = _uiState.value.pdfPageCount
        if (total <= 0) return
        val clamped = pageIndex.coerceIn(0, total - 1)
        if (clamped != _uiState.value.currentPdfPage) pagesTurned++
        val pct = ((clamped + 1).toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
        _uiState.update {
            it.copy(currentPdfPage = clamped, bookProgressPct = pct)
        }
        persistProgress()
    }

    fun scrubToFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val st = _uiState.value
        when (st.mode) {
            ReaderMode.SCAN -> {
                val pages = st.scanManifest?.pages?.size ?: return
                onScanPageChanged(((pages - 1) * clamped).toInt())
            }
            ReaderMode.PDF -> {
                val pages = st.pdfPageCount
                if (pages <= 0) return
                onPdfPageChanged(((pages - 1) * clamped).toInt())
            }
            ReaderMode.LENDING -> {
                val pages = st.lendingManifest?.totalPages ?: st.book?.pages ?: return
                if (pages <= 0) return
                onLendingPageChanged(((pages - 1) * clamped).toInt())
            }
            ReaderMode.TEXT -> {
                val chapters = st.parsedText?.chapters ?: return
                val target = chapters.lastOrNull { it.startFraction <= clamped } ?: chapters.first()
                goToChapter(target.index)
            }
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
            when (st.mode) {
                ReaderMode.TEXT -> {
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
                }

                ReaderMode.SCAN -> {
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

                ReaderMode.PDF -> {
                    val existing = st.bookmarks.firstOrNull {
                        it.mode == ReaderMode.PDF && it.scanPage == st.currentPdfPage
                    }
                    if (existing != null) {
                        libraryRepository.deleteBookmark(existing.id)
                    } else {
                        libraryRepository.saveBookmark(
                            book = book,
                            mode = ReaderMode.PDF,
                            chapterIndex = 0,
                            paragraphIndex = 0,
                            scanPage = st.currentPdfPage,
                            label = "Page ${st.currentPdfPage + 1}"
                        )
                    }
                }

                ReaderMode.LENDING -> {
                    val existing = st.bookmarks.firstOrNull {
                        it.mode == ReaderMode.LENDING && it.scanPage == st.currentLendingPage
                    }
                    if (existing != null) {
                        libraryRepository.deleteBookmark(existing.id)
                    } else {
                        libraryRepository.saveBookmark(
                            book = book,
                            mode = ReaderMode.LENDING,
                            chapterIndex = 0,
                            paragraphIndex = 0,
                            scanPage = st.currentLendingPage,
                            label = "Page ${st.currentLendingPage + 1}"
                        )
                    }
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

    fun setVolumeKeyPaging(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateReaderPreferences { it.copy(volumeKeyPaging = enabled) } }
    }

    fun openEditionPicker() {
        val book = _uiState.value.book ?: return
        val currentId = when (_uiState.value.mode) {
            ReaderMode.LENDING -> _uiState.value.lendingItemId
            ReaderMode.SCAN -> _uiState.value.scanManifest?.identifier ?: book.scanId
            else -> book.scanId
        }
        _uiState.update {
            it.copy(showEditionPicker = true, isLoadingEditions = true)
        }
        viewModelScope.launch {
            val lang = _uiState.value.prefs.language
            val editions = runCatching {
                contentRepository.listAvailableEditions(
                    book = book,
                    language = lang,
                    currentItemId = currentId
                )
            }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(isLoadingEditions = false, availableEditions = editions)
            }
        }
    }

    fun dismissEditionPicker() {
        _uiState.update { it.copy(showEditionPicker = false) }
    }

    fun switchToEdition(edition: BookEditionOption) {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            val lang = _uiState.value.prefs.language
            contentRepository.selectManualEdition(book, edition.itemId, lang)
            lendingBitmapCache.evictAll()
            _uiState.update {
                it.copy(
                    showEditionPicker = false,
                    isLoading = true,
                    loadingMessage = "Switching to edition ${edition.itemId}…",
                    lendingEmbedReloadNonce = it.lendingEmbedReloadNonce + 1
                )
            }
            if (_uiState.value.mode == ReaderMode.SCAN) {
                runCatching { contentRepository.loadIiifManifestById(edition.itemId) }
                    .onSuccess { manifest ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                mode = ReaderMode.SCAN,
                                scanManifest = manifest,
                                currentScanPage = 0,
                                bookProgressPct = (1f / manifest.pages.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                            )
                        }
                        persistProgress()
                    }
                    .onFailure {
                        loadLendingContent(book.copy(scanId = edition.itemId), 0, lang)
                    }
            } else {
                loadLendingContent(book.copy(scanId = edition.itemId), 0, lang)
            }
        }
    }

    fun setBookLanguage(language: BookLanguage) {
        if (language == _uiState.value.prefs.language) return
        viewModelScope.launch {
            prefsRepo.setPreferredLanguage(language)
            _uiState.update {
                it.copy(
                    prefs = it.prefs.copy(language = language),
                    lendingEmbedReloadNonce = it.lendingEmbedReloadNonce + 1
                )
            }
            loadContent(_uiState.value.mode)
        }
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
        val chapterTitle = when (st.mode) {
            ReaderMode.TEXT -> st.currentChapter?.let { ch ->
                listOfNotNull(ch.label, ch.subtitle).joinToString(" · ")
            }
            ReaderMode.SCAN -> "Page ${st.currentScanPage + 1}"
            ReaderMode.PDF -> "Page ${st.currentPdfPage + 1}"
            ReaderMode.LENDING -> "Page ${st.currentLendingPage + 1}"
        }
        val pageIndex = when (st.mode) {
            ReaderMode.PDF -> st.currentPdfPage
            ReaderMode.LENDING -> st.currentLendingPage
            else -> st.currentScanPage
        }
        val frac = (st.currentChapterPage + 1).toFloat() / st.totalPagesInChapter.coerceAtLeast(1)
        viewModelScope.launch {
            libraryRepository.updateReadingProgress(
                book = book,
                mode = st.mode,
                progressPct = st.bookProgressPct,
                chapterIndex = st.currentChapterIndex,
                chapterFrac = frac,
                scanPage = pageIndex,
                chapterTitle = chapterTitle
            )
        }
    }

    fun refreshIaSession() {
        val session = iaSessionManager.refreshSession()
        _uiState.update { it.copy(iaSession = session) }
    }

    suspend fun signInIa(email: String, password: String) =
        iaSessionManager.signInWithEmail(email, password)

    fun onIaConnected(duration: BorrowDuration = BorrowDuration.ONE_DAY) {
        val session = iaSessionManager.refreshSession()
        val itemId = _uiState.value.lendingItemId
        _uiState.update { it.copy(iaSession = session, showBorrowDurationPrompt = false) }
        if (session.isConnected && !itemId.isNullOrBlank()) {
            borrowCurrentBook(duration)
        }
    }

    fun openBorrowDurationPrompt() {
        _uiState.update { it.copy(showBorrowDurationPrompt = true) }
    }

    fun dismissBorrowDurationPrompt() {
        _uiState.update { it.copy(showBorrowDurationPrompt = false) }
    }

    fun borrowCurrentBook(duration: BorrowDuration = BorrowDuration.ONE_DAY) {
        val itemId = _uiState.value.lendingItemId ?: return
        if (_uiState.value.isBorrowActionRunning) return
        val bookTitle = _uiState.value.book?.title.orEmpty()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBorrowActionRunning = true,
                    showBorrowDurationPrompt = false,
                    lendingBannerMessage = null
                )
            }
            val result = iaSessionManager.borrowBook(
                identifier = itemId,
                bookId = bookId,
                bookTitle = bookTitle,
                duration = duration
            )
            if (result.success) {
                lendingBitmapCache.evictAll()
                val refreshedManifest = runCatching { iaSessionManager.fetchLendingManifest(itemId) }.getOrNull()
                val stillPreviewOnly = refreshedManifest != null &&
                    refreshedManifest.isPrintDisabledOnly &&
                    !refreshedManifest.isFullyUnlocked &&
                    !refreshedManifest.userHasBorrowed
                _uiState.update { cur ->
                    val newManifest = refreshedManifest ?: cur.lendingManifest
                    val needsEmbed = newManifest?.shouldProtectImages ?: cur.useProtectedEmbed
                    cur.copy(
                        isBorrowActionRunning = false,
                        lendingManifest = newManifest,
                        lendingGeneration = cur.lendingGeneration + 1,
                        useProtectedEmbed = needsEmbed,
                        lendingEmbedUrl = InternetArchiveSessionManager.buildBareEmbedReaderUrl(
                            itemId = itemId,
                            pageIndex = cur.currentLendingPage
                        ),
                        lendingEmbedReloadNonce = cur.lendingEmbedReloadNonce + 1,
                        activeLoan = if (stillPreviewOnly) null else (result.loan ?: cur.activeLoan),
                        isLendingBookBorrowed = !stillPreviewOnly &&
                            (newManifest?.isFullyUnlocked == true || newManifest?.userHasBorrowed == true || result.isBorrowed),
                        lendingBannerMessage = if (stillPreviewOnly) {
                            "Internet Archive only provides a limited preview for this title (full borrowing is restricted to print-disabled patrons)."
                        } else {
                            result.message
                        }
                    )
                }
                if (!_uiState.value.useProtectedEmbed) {
                    prefetchAdjacentLendingPages(_uiState.value.currentLendingPage)
                }
            } else {
                _uiState.update {
                    it.copy(
                        isBorrowActionRunning = false,
                        lendingBannerMessage = result.message
                    )
                }
            }
        }
    }

    fun returnCurrentBook() {
        val itemId = _uiState.value.lendingItemId ?: return
        if (_uiState.value.isBorrowActionRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBorrowActionRunning = true, lendingBannerMessage = null) }
            val result = iaSessionManager.returnBook(identifier = itemId, bookId = bookId)
            lendingBitmapCache.evictAll()
            val refreshedManifest = if (result.success) {
                runCatching { iaSessionManager.fetchLendingManifest(itemId) }.getOrNull()
            } else null
            _uiState.update { cur ->
                cur.copy(
                    isBorrowActionRunning = false,
                    lendingManifest = refreshedManifest ?: cur.lendingManifest,
                    lendingGeneration = cur.lendingGeneration + 1,
                    lendingEmbedReloadNonce = cur.lendingEmbedReloadNonce + 1,
                    activeLoan = if (result.success) null else cur.activeLoan,
                    isLendingBookBorrowed = if (result.success) false else cur.isLendingBookBorrowed,
                    lendingBannerMessage = result.message
                )
            }
        }
    }

    private suspend fun handleLoanAutoReturned() {
        val itemId = _uiState.value.lendingItemId ?: return
        lendingBitmapCache.evictAll()
        val refreshedManifest = runCatching { iaSessionManager.fetchLendingManifest(itemId) }.getOrNull()
        _uiState.update { cur ->
            cur.copy(
                lendingManifest = refreshedManifest ?: cur.lendingManifest,
                lendingGeneration = cur.lendingGeneration + 1,
                lendingEmbedReloadNonce = cur.lendingEmbedReloadNonce + 1,
                activeLoan = null,
                isLendingBookBorrowed = false,
                lendingBannerMessage = "Your loan period ended — book automatically returned."
            )
        }
    }

    fun dismissLendingBanner() {
        _uiState.update { it.copy(lendingBannerMessage = null) }
    }

    override fun onCleared() {
        finishReadingSession()
        lendingBitmapCache.evictAll()
        _uiState.value.pdfDocument?.close()
        super.onCleared()
    }
}
