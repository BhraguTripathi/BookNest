package com.booknest.android.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.booknest.android.core.ui.VolumeKeyPagingRegistry
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.BorrowDurationDialog
import com.booknest.android.core.ui.components.InternetArchiveConnectDialog
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.repository.BorrowDuration
import kotlinx.coroutines.delay

@Composable
fun BookReaderScreen(
    onClose: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = state.prefs.tone.palette()

    var showChrome by remember { mutableStateOf(true) }
    var autoHiddenOnce by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showIaConnectDialog by remember { mutableStateOf(false) }
    var pendingBorrowDuration by remember { mutableStateOf<BorrowDuration?>(null) }

    val isProtectedEmbedActive = state.mode == ReaderMode.LENDING &&
        state.useProtectedEmbed &&
        !state.lendingEmbedUrl.isNullOrBlank()

    val canSwitchEdition = state.book?.kind != BookKind.TEXTBOOK &&
        (state.mode == ReaderMode.LENDING || state.mode == ReaderMode.SCAN)

    LaunchedEffect(state.isLoading, state.errorMessage) {
        if (!autoHiddenOnce && !state.isLoading && state.errorMessage == null) {
            autoHiddenOnce = true
            delay(1500L)
            showChrome = false
        }
    }

    LaunchedEffect(state.lendingBannerMessage) {
        if (state.lendingBannerMessage != null) {
            delay(4500L)
            viewModel.dismissLendingBanner()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            VolumeKeyPagingRegistry.activeListener = null
            viewModel.finishReadingSession()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        when {
            state.isLoading -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                    Text(
                        text = state.loadingMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.dim,
                        textAlign = TextAlign.Center
                    )
                    state.downloadProgress?.let { progress ->
                        if (progress > 0f && progress < 1f) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = CoralAccent,
                                trackColor = palette.edge,
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }

            state.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Couldn't open this edition",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.ink
                    )
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.dim,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    BookNestSolidButton(
                        text = "Try Again",
                        onClick = { viewModel.loadContent(state.mode) },
                        modifier = Modifier.fillMaxWidth(0.7f)
                    )
                    if (canSwitchEdition) {
                        TextButton(onClick = viewModel::openEditionPicker) {
                            Text(
                                "Choose another edition / scan",
                                color = CoralAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else if (state.canFallbackToScan) {
                        TextButton(onClick = { viewModel.loadContent(ReaderMode.SCAN) }) {
                            Text(
                                "Read original printed pages instead",
                                color = CoralAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            state.mode == ReaderMode.TEXT && state.currentChapter != null -> {
                GutenbergTextReaderContent(
                    bookTitle = state.book?.title.orEmpty(),
                    chapter = state.currentChapter!!,
                    bookProgressPct = state.bookProgressPct,
                    openChapterAtEnd = state.openChapterAtEnd,
                    prefs = state.prefs,
                    palette = palette,
                    chapterHighlights = state.highlights.filter { it.chapterIndex == state.currentChapterIndex },
                    hasPrevChapter = state.currentChapterIndex > 0,
                    hasNextChapter = state.currentChapterIndex < (state.parsedText?.chapters?.lastIndex ?: 0),
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onChapterPageChanged,
                    onChapterEndConsumed = viewModel::consumeOpenChapterAtEnd,
                    onNextChapter = { viewModel.nextChapter() },
                    onPrevChapter = { openAtEnd -> viewModel.previousChapter(openAtEnd) },
                    onWordTapped = viewModel::lookupWord,
                    onParagraphLongPressed = viewModel::openHighlightEditor
                )
            }

            state.mode == ReaderMode.SCAN && state.scanManifest != null -> {
                IiifScanReaderContent(
                    bookTitle = state.book?.title.orEmpty(),
                    manifest = state.scanManifest!!,
                    currentPage = state.currentScanPage,
                    isNightMode = palette.isDark,
                    volumeKeyPaging = state.prefs.volumeKeyPaging,
                    palette = palette,
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onScanPageChanged
                )
            }

            state.mode == ReaderMode.PDF && state.pdfDocument != null -> {
                PdfReaderContent(
                    bookTitle = state.book?.title.orEmpty(),
                    document = state.pdfDocument!!,
                    currentPage = state.currentPdfPage,
                    isNightMode = palette.isDark,
                    volumeKeyPaging = state.prefs.volumeKeyPaging,
                    palette = palette,
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onPdfPageChanged
                )
            }

            state.mode == ReaderMode.LENDING && isProtectedEmbedActive -> {
                key(state.lendingItemId) {
                    ProtectedLendingRealBookContent(
                        book = state.book,
                        manifest = state.lendingManifest,
                        itemId = state.lendingItemId.orEmpty(),
                        embedUrl = state.lendingEmbedUrl!!,
                        reloadNonce = state.lendingEmbedReloadNonce,
                        currentPage = state.currentLendingPage,
                        volumeKeyPaging = state.prefs.volumeKeyPaging,
                        palette = palette,
                        isIaConnected = state.iaSession.isConnected,
                        isBorrowed = state.isLendingBookBorrowed,
                        isBorrowActionRunning = state.isBorrowActionRunning,
                        onToggleChrome = { showChrome = !showChrome },
                        onPageChanged = viewModel::onLendingPageChanged,
                        onBorrowClick = viewModel::openBorrowDurationPrompt,
                        onSwitchEditionClick = viewModel::openEditionPicker
                    )
                }
            }

            state.mode == ReaderMode.LENDING && state.lendingManifest != null -> {
                LendingRealBookReaderContent(
                    book = state.book,
                    manifest = state.lendingManifest!!,
                    generation = state.lendingGeneration,
                    currentPage = state.currentLendingPage,
                    isNightMode = palette.isDark,
                    volumeKeyPaging = state.prefs.volumeKeyPaging,
                    palette = palette,
                    isIaConnected = state.iaSession.isConnected,
                    isBorrowed = state.isLendingBookBorrowed,
                    isBorrowActionRunning = state.isBorrowActionRunning,
                    loadPageBitmap = viewModel::loadLendingPageBitmap,
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onLendingPageChanged,
                    onBorrowClick = viewModel::openBorrowDurationPrompt,
                    onSwitchEditionClick = viewModel::openEditionPicker
                )
            }
        }

        // Floating Top Reader Bar across ALL real-book modes (TEXT / SCAN / PDF / LENDING)
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = palette.page.copy(alpha = 0.97f),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close reader",
                            tint = palette.ink
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.book?.title.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when (state.mode) {
                            ReaderMode.TEXT -> state.currentChapter?.label.orEmpty()
                            ReaderMode.SCAN -> "Page ${state.currentScanPage + 1} of ${state.scanManifest?.pages?.size ?: 1}"
                            ReaderMode.PDF -> "Page ${state.currentPdfPage + 1} of ${state.pdfPageCount.coerceAtLeast(1)}"
                            ReaderMode.LENDING -> {
                                val total = state.lendingManifest?.totalPages?.coerceAtLeast(1)
                                val pagePrefix = if (total != null) {
                                    "Page ${state.currentLendingPage + 1} of $total"
                                } else {
                                    "Page ${state.currentLendingPage + 1}"
                                }
                                val isPreviewOnly = state.lendingManifest?.isPrintDisabledOnly == true &&
                                    !state.isLendingBookBorrowed
                                val loanLabel = when {
                                    state.activeLoan != null -> "Borrowed · ${state.activeLoan!!.remainingLabel()}"
                                    state.isLendingBookBorrowed -> "Borrowed"
                                    isPreviewOnly -> "Limited Preview"
                                    else -> "Preview"
                                }
                                "$pagePrefix · $loanLabel"
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.mode == ReaderMode.LENDING && state.isLendingBookBorrowed) {
                                Color(0xFF1E7E34)
                            } else {
                                palette.dim
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (state.mode == ReaderMode.LENDING) {
                        val isPreviewOnly = state.lendingManifest?.isPrintDisabledOnly == true &&
                            !state.isLendingBookBorrowed
                        if (isPreviewOnly) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.edge.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = viewModel::openEditionPicker)
                            ) {
                                Text(
                                    text = "Editions",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CoralAccent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        } else if (!state.iaSession.isConnected) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CoralAccent,
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = viewModel::openBorrowDurationPrompt)
                            ) {
                                Text(
                                    text = "Borrow",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SurfaceWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else if (!state.lendingItemId.isNullOrBlank()) {
                            if (state.isBorrowActionRunning) {
                                CircularProgressIndicator(
                                    color = CoralAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .size(18.dp)
                                )
                            } else if (state.isLendingBookBorrowed) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.edge.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = viewModel::returnCurrentBook)
                                ) {
                                    Text(
                                        text = "Return",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.ink,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CoralAccent,
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = viewModel::openBorrowDurationPrompt)
                                ) {
                                    Text(
                                        text = "Borrow",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SurfaceWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.edge.copy(alpha = 0.5f),
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAppearanceSheet = true }
                    ) {
                        Text(
                            text = state.prefs.language.shortBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }

                    if (canSwitchEdition) {
                        IconButton(onClick = viewModel::openEditionPicker) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                                contentDescription = "Switch edition",
                                tint = palette.ink
                            )
                        }
                    }

                    IconButton(onClick = { showAppearanceSheet = true }) {
                        Text(
                            text = "Aa",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.ink
                        )
                    }
                    IconButton(onClick = viewModel::toggleBookmark) {
                        Icon(
                            imageVector = if (state.isCurrentPositionBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (state.isCurrentPositionBookmarked) CoralAccent else palette.ink
                        )
                    }
                    IconButton(onClick = { showTocSheet = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "Chapters & Notes",
                            tint = palette.ink
                        )
                    }
                }
            }
        }

        // Transient lending status banner
        AnimatedVisibility(
            visible = state.lendingBannerMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = if (showChrome) 64.dp else 14.dp, start = 16.dp, end = 16.dp)
        ) {
            state.lendingBannerMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CharcoalDark,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = SurfaceWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = SurfaceWhite.copy(alpha = 0.78f),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = viewModel::dismissLendingBanner)
                        )
                    }
                }
            }
        }

        // Bottom Reader Progress Scrubber
        AnimatedVisibility(
            visible = showChrome && !state.isLoading && state.errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = palette.page.copy(alpha = 0.96f),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Slider(
                        value = state.bookProgressPct.coerceIn(0f, 1f),
                        onValueChange = viewModel::scrubToFraction,
                        colors = SliderDefaults.colors(
                            thumbColor = CoralAccent,
                            activeTrackColor = CoralAccent,
                            inactiveTrackColor = palette.edge
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when (state.mode) {
                                ReaderMode.TEXT -> "Page ${state.currentChapterPage + 1} of ${state.totalPagesInChapter}"
                                ReaderMode.SCAN -> "Scan ${state.currentScanPage + 1} of ${state.scanManifest?.pages?.size ?: 1}"
                                ReaderMode.PDF -> "Page ${state.currentPdfPage + 1} of ${state.pdfPageCount.coerceAtLeast(1)}"
                                ReaderMode.LENDING -> "Page ${state.currentLendingPage + 1} of ${state.lendingManifest?.totalPages?.coerceAtLeast(1) ?: 1}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.dim
                        )
                        Text(
                            text = "${(state.bookProgressPct * 100).toInt()}% read",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.ink
                        )
                    }
                }
            }
        }

        state.dictionaryPopup?.let { popup ->
            FloatingDictionaryCard(
                popup = popup,
                onDismiss = viewModel::dismissDictionary,
                onHighlightPassage = { viewModel.openHighlightEditor(popup.paragraph) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
            )
        }
    }

    state.highlightEditorParagraph?.let { para ->
        HighlightEditorSheet(
            paragraph = para,
            onDismiss = viewModel::dismissHighlightEditor,
            onSave = { colorKey, note -> viewModel.saveHighlight(para, colorKey, note) }
        )
    }

    if (showAppearanceSheet) {
        AppearanceBottomSheet(
            prefs = state.prefs,
            isScanMode = state.mode != ReaderMode.TEXT,
            canSwitchEdition = canSwitchEdition,
            onToneChange = viewModel::setTone,
            onFontSizeChange = viewModel::setFontSize,
            onFontFaceChange = viewModel::setFontFace,
            onScrollModeChange = viewModel::setScrollMode,
            onVolumeKeyPagingChange = viewModel::setVolumeKeyPaging,
            onLanguageChange = { lang ->
                showAppearanceSheet = false
                viewModel.setBookLanguage(lang)
            },
            onOpenEditionPicker = viewModel::openEditionPicker,
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (state.showEditionPicker) {
        EditionPickerSheet(
            editions = state.availableEditions,
            isLoading = state.isLoadingEditions,
            onSelectEdition = viewModel::switchToEdition,
            onDismiss = viewModel::dismissEditionPicker
        )
    }

    if (showTocSheet) {
        ReaderContentsSheet(
            state = state,
            onSelectChapter = { idx ->
                viewModel.goToChapter(idx)
                showTocSheet = false
            },
            onSelectScanPage = { pg ->
                viewModel.onScanPageChanged(pg)
                showTocSheet = false
            },
            onSelectPdfPage = { pg ->
                viewModel.onPdfPageChanged(pg)
                showTocSheet = false
            },
            onSelectLendingPage = { pg ->
                viewModel.onLendingPageChanged(pg)
                showTocSheet = false
            },
            onDeleteHighlight = viewModel::deleteHighlight,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDismiss = { showTocSheet = false }
        )
    }

    if (state.showBorrowDurationPrompt) {
        BorrowDurationDialog(
            bookTitle = state.book?.title.orEmpty(),
            isIaConnected = state.iaSession.isConnected,
            initialDuration = BorrowDuration.ONE_DAY,
            onDismiss = viewModel::dismissBorrowDurationPrompt,
            onConfirmBorrow = { duration ->
                viewModel.dismissBorrowDurationPrompt()
                if (state.iaSession.isConnected) {
                    viewModel.borrowCurrentBook(duration)
                } else {
                    pendingBorrowDuration = duration
                    showIaConnectDialog = true
                }
            },
            onPreviewOnly = viewModel::dismissBorrowDurationPrompt
        )
    }

    if (showIaConnectDialog) {
        InternetArchiveConnectDialog(
            onDismiss = {
                showIaConnectDialog = false
                pendingBorrowDuration = null
                viewModel.refreshIaSession()
            },
            onConnected = {
                showIaConnectDialog = false
                val dur = pendingBorrowDuration ?: BorrowDuration.ONE_DAY
                pendingBorrowDuration = null
                viewModel.onIaConnected(dur)
            },
            onSignInWithEmail = viewModel::signInIa
        )
    }
}
