package com.booknest.android.feature.reader

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.core.graphics.createBitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.BookTypographicCover
import com.booknest.android.core.ui.components.BorrowDurationDialog
import com.booknest.android.core.ui.components.InternetArchiveConnectDialog
import com.booknest.android.core.ui.components.SegmentedPillBar
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.HighlightColor
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.PlusJakartaSans
import com.booknest.android.core.ui.theme.ReaderPalette
import com.booknest.android.core.ui.theme.ReaderTone
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookChapter
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.ReadingBookmark
import com.booknest.android.data.model.ReadingHighlight
import com.booknest.android.data.repository.BorrowDuration
import com.booknest.android.data.repository.LendingBookManifest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

    // Auto-fade toolbar shortly after book opens for pure real-book immersion across ALL modes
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
        onDispose { viewModel.finishReadingSession() }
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
                    if (state.canFallbackToScan) {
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
                        palette = palette,
                        isIaConnected = state.iaSession.isConnected,
                        isBorrowed = state.isLendingBookBorrowed,
                        isBorrowActionRunning = state.isBorrowActionRunning,
                        onToggleChrome = { showChrome = !showChrome },
                        onPageChanged = viewModel::onLendingPageChanged,
                        onBorrowClick = viewModel::openBorrowDurationPrompt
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
                    palette = palette,
                    isIaConnected = state.iaSession.isConnected,
                    isBorrowed = state.isLendingBookBorrowed,
                    isBorrowActionRunning = state.isBorrowActionRunning,
                    loadPageBitmap = viewModel::loadLendingPageBitmap,
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onLendingPageChanged,
                    onSignInClick = { showIaConnectDialog = true },
                    onBorrowClick = viewModel::openBorrowDurationPrompt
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
                                modifier = Modifier.padding(end = 2.dp)
                            ) {
                                Text(
                                    text = "Preview",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = palette.dim,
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

        // Transient lending status banner (visible even when chrome is hidden, auto-dismisses)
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

        // Bottom Reader Progress Scrubber (unified across ALL real-book modes including borrowed books)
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

        // Floating Dictionary Definition Card (matches Book Reader mockup!)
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

    // Highlight & Note Editor Bottom Sheet
    state.highlightEditorParagraph?.let { para ->
        HighlightEditorSheet(
            paragraph = para,
            onDismiss = viewModel::dismissHighlightEditor,
            onSave = { colorKey, note -> viewModel.saveHighlight(para, colorKey, note) }
        )
    }

    // Aa Appearance Sheet
    if (showAppearanceSheet) {
        AppearanceBottomSheet(
            prefs = state.prefs,
            isScanMode = state.mode != ReaderMode.TEXT,
            onToneChange = viewModel::setTone,
            onFontSizeChange = viewModel::setFontSize,
            onFontFaceChange = viewModel::setFontFace,
            onScrollModeChange = viewModel::setScrollMode,
            onLanguageChange = { lang ->
                showAppearanceSheet = false
                viewModel.setBookLanguage(lang)
            },
            onDismiss = { showAppearanceSheet = false }
        )
    }

    // Table of Contents / Bookmarks / Highlights Drawer Sheet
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

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun GutenbergTextReaderContent(
    bookTitle: String,
    chapter: BookChapter,
    bookProgressPct: Float,
    openChapterAtEnd: Boolean,
    prefs: ReaderPreferences,
    palette: ReaderPalette,
    chapterHighlights: List<ReadingHighlight>,
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    onToggleChrome: () -> Unit,
    onPageChanged: (page: Int, total: Int) -> Unit,
    onChapterEndConsumed: () -> Unit,
    onNextChapter: () -> Unit,
    onPrevChapter: (openAtEnd: Boolean) -> Unit,
    onWordTapped: (word: String, paragraph: BookParagraph) -> Unit,
    onParagraphLongPressed: (BookParagraph) -> Unit
) {
    val fontFamily = if (prefs.fontFace == ReaderFontFace.SERIF) Literata else PlusJakartaSans
    val highlightByPara = remember(chapterHighlights) {
        chapterHighlights.associateBy { it.paragraphIndex }
    }

    if (prefs.scrollMode) {
        val scrollState = rememberScrollState()
        LaunchedEffect(chapter.index) {
            scrollState.scrollTo(0)
            onPageChanged(0, 1)
            if (openChapterAtEnd) onChapterEndConsumed()
        }
        RealBookPaperSurface(palette = palette) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleChrome
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 28.dp, end = 26.dp, top = 68.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                ChapterHeaderBlock(chapter = chapter, palette = palette, fontFamily = fontFamily)
                chapter.paragraphs.forEachIndexed { idx, para ->
                    ReaderParagraphBlock(
                        paragraph = para,
                        indentFirstLine = idx > 0 && !para.isOpeningDropCap && !para.isVerse && !para.isSceneBreak,
                        highlight = highlightByPara[para.index],
                        fontSizeSp = prefs.fontSizeSp,
                        fontFamily = fontFamily,
                        palette = palette,
                        onWordTapped = { word -> onWordTapped(word, para) },
                        onLongPress = { onParagraphLongPressed(para) },
                        onTapBlank = onToggleChrome
                    )
                }
                ChapterNavFooter(
                    hasPrev = hasPrevChapter,
                    hasNext = hasNextChapter,
                    palette = palette,
                    onPrev = { onPrevChapter(false) },
                    onNext = onNextChapter
                )
            }
        }
    } else {
        // Real-Book 3D Page-Flip Mode sized cleanly to the device viewport
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val heightFactor = (maxHeight.value / 760f).coerceIn(0.72f, 1.35f)
            val charsPerPage = remember(prefs.fontSizeSp, heightFactor) {
                ((980f * heightFactor * (18f / prefs.fontSizeSp.toFloat()))).toInt().coerceIn(480, 1380)
            }
            val pages: List<List<BookParagraph>> = remember(chapter.index, charsPerPage) {
                paginateParagraphs(chapter.paragraphs, charsPerPage)
            }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
            val scope = rememberCoroutineScope()

            LaunchedEffect(chapter.index, pages.size, openChapterAtEnd) {
                val target = if (openChapterAtEnd) pages.lastIndex else 0
                pagerState.scrollToPage(target)
                onPageChanged(target, pages.size)
                if (openChapterAtEnd) onChapterEndConsumed()
            }
            LaunchedEffect(pagerState.currentPage, pages.size) {
                onPageChanged(pagerState.currentPage, pages.size)
            }

            fun turnNext() {
                if (pagerState.currentPage < pages.lastIndex) {
                    scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                } else if (hasNextChapter) {
                    onNextChapter()
                }
            }

            fun turnPrevious() {
                if (pagerState.currentPage > 0) {
                    scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                } else if (hasPrevChapter) {
                    onPrevChapter(true)
                }
            }

            RealBookPageFlipPager(
                pagerState = pagerState,
                palette = palette,
                modifier = Modifier.fillMaxSize()
            ) { pageIdx ->
                val pageParas = pages[pageIdx]
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = 28.dp, end = 26.dp, top = 14.dp, bottom = 14.dp)
                    ) {
                        // Authentic printed-book running header
                        BookRunningHeader(
                            text = if (pageIdx == 0) bookTitle else chapter.label,
                            palette = palette,
                            fontFamily = fontFamily
                        )

                        // Page body
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(top = 12.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (pageIdx == 0) {
                                ChapterHeaderBlock(chapter = chapter, palette = palette, fontFamily = fontFamily)
                            }

                            pageParas.forEachIndexed { localIdx, para ->
                                val isChapterOpening = pageIdx == 0 && localIdx == 0
                                ReaderParagraphBlock(
                                    paragraph = para,
                                    indentFirstLine = !isChapterOpening && !para.isOpeningDropCap && !para.isVerse && !para.isSceneBreak,
                                    highlight = highlightByPara[para.index],
                                    fontSizeSp = prefs.fontSizeSp,
                                    fontFamily = fontFamily,
                                    palette = palette,
                                    onWordTapped = { word -> onWordTapped(word, para) },
                                    onLongPress = { onParagraphLongPressed(para) },
                                    onTapBlank = onToggleChrome
                                )
                            }

                            if (pageIdx == pages.lastIndex) {
                                Spacer(Modifier.height(10.dp))
                                ChapterNavFooter(
                                    hasPrev = hasPrevChapter,
                                    hasNext = hasNextChapter,
                                    palette = palette,
                                    onPrev = { onPrevChapter(true) },
                                    onNext = {
                                        onNextChapter()
                                        scope.launch { pagerState.scrollToPage(0) }
                                    }
                                )
                            }
                        }

                        // Authentic printed-book folio footer
                        BookFolioFooter(
                            pageNumber = pageIdx + 1,
                            totalPages = pages.size,
                            progressPct = bookProgressPct,
                            palette = palette,
                            fontFamily = fontFamily
                        )
                    }

                    // Invisible tactile left/right page-edge tap zones for effortless one-hand page turns
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .width(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = ::turnPrevious
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = ::turnNext
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun BookRunningHeader(
    text: String,
    palette: ReaderPalette,
    fontFamily: androidx.compose.ui.text.font.FontFamily
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text.uppercase(),
            style = TextStyle(
                fontFamily = fontFamily,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Medium,
                color = palette.dim.copy(alpha = 0.8f)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(
            color = palette.edge.copy(alpha = 0.55f),
            thickness = 0.6.dp,
            modifier = Modifier.fillMaxWidth(0.32f)
        )
    }
}

@Composable
private fun BookFolioFooter(
    pageNumber: Int,
    totalPages: Int,
    progressPct: Float?,
    palette: ReaderPalette,
    fontFamily: androidx.compose.ui.text.font.FontFamily
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalDivider(
            color = palette.edge.copy(alpha = 0.45f),
            thickness = 0.6.dp
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = progressPct?.let { "${(it * 100).toInt()}%" }.orEmpty(),
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    color = palette.dim.copy(alpha = 0.72f)
                )
            )
            Text(
                text = "— $pageNumber —",
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                    color = palette.dim
                )
            )
            Text(
                text = "$pageNumber / $totalPages",
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    color = palette.dim.copy(alpha = 0.72f)
                )
            )
        }
    }
}

@Composable
private fun ChapterHeaderBlock(
    chapter: BookChapter,
    palette: ReaderPalette,
    fontFamily: androidx.compose.ui.text.font.FontFamily
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = chapter.label.uppercase(),
            style = TextStyle(
                fontFamily = fontFamily,
                fontSize = 12.sp,
                letterSpacing = 2.2.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoralAccent
            )
        )
        chapter.subtitle?.let { sub ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = sub,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 23.sp,
                    lineHeight = 30.sp,
                    color = palette.ink
                ),
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "❦",
            style = TextStyle(fontSize = 13.sp, color = palette.dim.copy(alpha = 0.65f))
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("DEPRECATION")
@Composable
private fun ReaderParagraphBlock(
    paragraph: BookParagraph,
    indentFirstLine: Boolean,
    highlight: ReadingHighlight?,
    fontSizeSp: Int,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    palette: ReaderPalette,
    onWordTapped: (String) -> Unit,
    onLongPress: () -> Unit,
    onTapBlank: () -> Unit
) {
    if (paragraph.isSceneBreak) {
        Text(
            text = "❦   ❦   ❦",
            style = MaterialTheme.typography.labelMedium,
            color = palette.dim.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTapBlank
                )
        )
        return
    }

    val hlColor = highlight?.let { HighlightColor.fromKey(it.colorKey).fillFor(palette.isDark) }
    val displayText = remember(paragraph.text, indentFirstLine) {
        if (indentFirstLine) "\u2003\u2003${paragraph.text}" else paragraph.text
    }
    val annotated = remember(displayText, hlColor, palette.ink, paragraph.isOpeningDropCap, fontSizeSp) {
        buildParagraphAnnotatedString(
            raw = displayText,
            highlightBg = hlColor,
            dropCap = paragraph.isOpeningDropCap,
            fontSizeSp = fontSizeSp
        )
    }

    val textStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.66f).sp,
        color = palette.ink,
        textAlign = if (paragraph.isVerse) TextAlign.Start else TextAlign.Justify
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (paragraph.isVerse) 16.dp else 0.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapBlank,
                onLongClick = onLongPress
            )
    ) {
        ClickableText(
            text = annotated,
            style = textStyle,
            onClick = { offset ->
                val word = extractWordAt(annotated.text, offset)
                if (word.length >= 3) {
                    onWordTapped(word)
                } else {
                    onTapBlank()
                }
            }
        )
        if (!highlight?.note.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Note: ${highlight?.note}",
                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                color = CoralAccent
            )
        }
    }
}

@Composable
private fun ChapterNavFooter(
    hasPrev: Boolean,
    hasNext: Boolean,
    palette: ReaderPalette,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (hasPrev) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.edge.copy(alpha = 0.65f),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onPrev)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
                    Text("Previous chapter", style = MaterialTheme.typography.labelMedium, color = palette.ink)
                }
            }
        } else {
            Spacer(Modifier.width(1.dp))
        }

        if (hasNext) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CoralAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onNext)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Next chapter", style = MaterialTheme.typography.labelMedium, color = SurfaceWhite)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = SurfaceWhite, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun IiifScanReaderContent(
    bookTitle: String,
    manifest: IiifManifest,
    currentPage: Int,
    isNightMode: Boolean,
    palette: ReaderPalette,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, manifest.pages.lastIndex),
        pageCount = { manifest.pages.size }
    )
    var activePageZoomed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentPage) {
        if (pagerState.currentPage != currentPage && currentPage in manifest.pages.indices) {
            pagerState.scrollToPage(currentPage)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        activePageZoomed = false
        onPageChanged(pagerState.currentPage)
    }

    val nightInvertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 235f,
                    0f, -0.88f, 0f, 0f, 232f,
                    0f, 0f, -0.88f, 0f, 226f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    RealBookPageFlipPager(
        pagerState = pagerState,
        palette = palette,
        userScrollEnabled = !activePageZoomed,
        modifier = Modifier.fillMaxSize()
    ) { pageIdx ->
        var scale by remember(pageIdx) { mutableFloatStateOf(1f) }
        var offset by remember(pageIdx) { mutableStateOf(Offset.Zero) }
        val page = manifest.pages[pageIdx]

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(pageIdx) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            if (scale > 1.05f) {
                                onToggleChrome()
                            } else {
                                val fracX = tapOffset.x / size.width.coerceAtLeast(1)
                                when {
                                    fracX < 0.22f && pagerState.currentPage > 0 ->
                                        scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                                    fracX > 0.78f && pagerState.currentPage < manifest.pages.lastIndex ->
                                        scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                                    else -> onToggleChrome()
                                }
                            }
                        },
                        onDoubleTap = {
                            if (scale > 1.1f) {
                                scale = 1f
                                offset = Offset.Zero
                                activePageZoomed = false
                            } else {
                                scale = 2.2f
                                activePageZoomed = true
                            }
                        }
                    )
                }
                .pointerInput(pageIdx) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            if (pointerCount >= 2 || scale > 1.05f) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                                scale = nextScale
                                activePageZoomed = nextScale > 1.05f
                                offset = if (nextScale > 1.05f) offset + pan else Offset.Zero
                                if (pointerCount >= 2 || nextScale > 1.05f) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                BookRunningHeader(text = bookTitle, palette = palette, fontFamily = Literata)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = page.imageUrlForWidth(1000),
                        contentDescription = "Page ${page.label}",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (isNightMode) nightInvertFilter else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            ),
                        loading = {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = CoralAccent, strokeWidth = 2.5.dp)
                            }
                        }
                    )
                }
                BookFolioFooter(
                    pageNumber = pageIdx + 1,
                    totalPages = manifest.pages.size,
                    progressPct = (pageIdx + 1).toFloat() / manifest.pages.size.coerceAtLeast(1),
                    palette = palette,
                    fontFamily = Literata
                )
            }
        }
    }
}

@Composable
private fun PdfReaderContent(
    bookTitle: String,
    document: PdfBookDocument,
    currentPage: Int,
    isNightMode: Boolean,
    palette: ReaderPalette,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit
) {
    val pageCount = document.pageCount.coerceAtLeast(1)
    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, pageCount - 1),
        pageCount = { pageCount }
    )
    var activePageZoomed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentPage) {
        if (pagerState.currentPage != currentPage && currentPage in 0 until pageCount) {
            pagerState.scrollToPage(currentPage)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        activePageZoomed = false
        onPageChanged(pagerState.currentPage)
    }

    val nightInvertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 235f,
                    0f, -0.88f, 0f, 0f, 232f,
                    0f, 0f, -0.88f, 0f, 226f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    RealBookPageFlipPager(
        pagerState = pagerState,
        palette = palette,
        beyondViewportPageCount = 1,
        userScrollEnabled = !activePageZoomed,
        modifier = Modifier.fillMaxSize()
    ) { pageIdx ->
        var scale by remember(pageIdx) { mutableFloatStateOf(1f) }
        var offset by remember(pageIdx) { mutableStateOf(Offset.Zero) }

        val bitmap by produceState<Bitmap?>(initialValue = null, key1 = pageIdx, key2 = document) {
            value = document.renderPage(pageIdx)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(pageIdx) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            if (scale > 1.05f) {
                                onToggleChrome()
                            } else {
                                val fracX = tapOffset.x / size.width.coerceAtLeast(1)
                                when {
                                    fracX < 0.22f && pagerState.currentPage > 0 ->
                                        scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                                    fracX > 0.78f && pagerState.currentPage < pageCount - 1 ->
                                        scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                                    else -> onToggleChrome()
                                }
                            }
                        },
                        onDoubleTap = {
                            if (scale > 1.1f) {
                                scale = 1f
                                offset = Offset.Zero
                                activePageZoomed = false
                            } else {
                                scale = 2.2f
                                activePageZoomed = true
                            }
                        }
                    )
                }
                .pointerInput(pageIdx) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            if (pointerCount >= 2 || scale > 1.05f) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                                scale = nextScale
                                activePageZoomed = nextScale > 1.05f
                                offset = if (nextScale > 1.05f) offset + pan else Offset.Zero
                                if (pointerCount >= 2 || nextScale > 1.05f) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                BookRunningHeader(text = bookTitle, palette = palette, fontFamily = Literata)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val rendered = bitmap
                    if (rendered != null) {
                        Image(
                            bitmap = rendered.asImageBitmap(),
                            contentDescription = "Page ${pageIdx + 1}",
                            contentScale = ContentScale.Fit,
                            colorFilter = if (isNightMode) nightInvertFilter else null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    } else {
                        CircularProgressIndicator(color = CoralAccent, strokeWidth = 2.5.dp)
                    }
                }
                BookFolioFooter(
                    pageNumber = pageIdx + 1,
                    totalPages = pageCount,
                    progressPct = (pageIdx + 1).toFloat() / pageCount.coerceAtLeast(1),
                    palette = palette,
                    fontFamily = Literata
                )
            }
        }
    }
}

private sealed interface LendingPageLoadState {
    data object Loading : LendingPageLoadState
    data class Loaded(val bitmap: Bitmap) : LendingPageLoadState
    data object Failed : LendingPageLoadState
}

@Composable
private fun LendingRealBookReaderContent(
    book: Book?,
    manifest: LendingBookManifest,
    generation: Int,
    currentPage: Int,
    isNightMode: Boolean,
    palette: ReaderPalette,
    isIaConnected: Boolean,
    isBorrowed: Boolean,
    isBorrowActionRunning: Boolean,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onSignInClick: () -> Unit,
    onBorrowClick: () -> Unit
) {
    val pageCount = manifest.totalPages.coerceAtLeast(1)
    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, pageCount - 1),
        pageCount = { pageCount }
    )
    var activePageZoomed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentPage) {
        if (pagerState.currentPage != currentPage && currentPage in 0 until pageCount) {
            pagerState.scrollToPage(currentPage)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        activePageZoomed = false
        onPageChanged(pagerState.currentPage)
    }

    val nightInvertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 235f,
                    0f, -0.88f, 0f, 0f, 232f,
                    0f, 0f, -0.88f, 0f, 226f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    RealBookPageFlipPager(
        pagerState = pagerState,
        palette = palette,
        beyondViewportPageCount = 1,
        userScrollEnabled = !activePageZoomed,
        modifier = Modifier.fillMaxSize()
    ) { pageIdx ->
        val page = manifest.pages.getOrNull(pageIdx)
        var scale by remember(pageIdx, generation) { mutableFloatStateOf(1f) }
        var offset by remember(pageIdx, generation) { mutableStateOf(Offset.Zero) }
        var retryNonce by remember(pageIdx, generation) { mutableIntStateOf(0) }

        val loadState by produceState<LendingPageLoadState>(
            initialValue = LendingPageLoadState.Loading,
            key1 = pageIdx,
            key2 = generation,
            key3 = retryNonce
        ) {
            value = if (page != null && page.viewable) {
                val bmp = loadPageBitmap(pageIdx)
                if (bmp != null) LendingPageLoadState.Loaded(bmp) else LendingPageLoadState.Failed
            } else {
                LendingPageLoadState.Failed
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(pageIdx, page?.viewable) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            if (scale > 1.05f) {
                                onToggleChrome()
                            } else {
                                val fracX = tapOffset.x / size.width.coerceAtLeast(1)
                                when {
                                    fracX < 0.22f && pagerState.currentPage > 0 ->
                                        scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                                    fracX > 0.78f && pagerState.currentPage < pageCount - 1 ->
                                        scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                                    else -> onToggleChrome()
                                }
                            }
                        },
                        onDoubleTap = {
                            if (page?.viewable == true) {
                                if (scale > 1.1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                    activePageZoomed = false
                                } else {
                                    scale = 2.2f
                                    activePageZoomed = true
                                }
                            }
                        }
                    )
                }
                .pointerInput(pageIdx, page?.viewable) {
                    if (page?.viewable == true) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pointerCount = event.changes.count { it.pressed }
                                if (pointerCount >= 2 || scale > 1.05f) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                                    scale = nextScale
                                    activePageZoomed = nextScale > 1.05f
                                    offset = if (nextScale > 1.05f) offset + pan else Offset.Zero
                                    if (pointerCount >= 2 || nextScale > 1.05f) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                BookRunningHeader(
                    text = book?.title.orEmpty(),
                    palette = palette,
                    fontFamily = Literata
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        page == null || !page.viewable -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                book?.let { currentBook ->
                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .aspectRatio(0.67f)
                                            .shadow(10.dp, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                    ) {
                                        val coverUrl = currentBook.bestCoverUrl("M")
                                        if (coverUrl != null) {
                                            SubcomposeAsyncImage(
                                                model = coverUrl,
                                                contentDescription = currentBook.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                                loading = { BookTypographicCover(currentBook) },
                                                error = { BookTypographicCover(currentBook) }
                                            )
                                        } else {
                                            BookTypographicCover(currentBook)
                                        }
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = CoralAccent.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = CoralAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "BORROW TO UNLOCK FULL BOOK",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = CoralAccent
                                        )
                                    }
                                }

                                Text(
                                    text = if (!isIaConnected) {
                                        "Sign in to read every page"
                                    } else if (isBorrowed) {
                                        "Refreshing borrowed page…"
                                    } else {
                                        "Borrow this book to keep reading"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = Literata),
                                    color = palette.ink,
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = "Free preview includes ${manifest.viewablePages} of ${manifest.totalPages} pages. " +
                                        if (!isIaConnected) {
                                            "Connect your free Internet Archive account to borrow and read every page right here."
                                        } else {
                                            "Choose how long to borrow (default 1 Day) — BookNest returns it automatically when the loan ends."
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.dim,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(4.dp))

                                if (isBorrowActionRunning) {
                                    CircularProgressIndicator(
                                        color = CoralAccent,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else if (!isIaConnected) {
                                    BookNestSolidButton(
                                        text = "Sign In & Borrow (1 Day)",
                                        onClick = onBorrowClick,
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    )
                                } else {
                                    BookNestSolidButton(
                                        text = "Choose Borrow Duration",
                                        onClick = onBorrowClick,
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    )
                                }
                            }
                        }

                        loadState is LendingPageLoadState.Loaded -> {
                            val bmp = (loadState as LendingPageLoadState.Loaded).bitmap
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = page.label,
                                contentScale = ContentScale.Fit,
                                colorFilter = if (isNightMode) nightInvertFilter else null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offset.x,
                                        translationY = offset.y
                                    )
                            )
                        }

                        loadState is LendingPageLoadState.Loading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = CoralAccent, strokeWidth = 2.5.dp)
                                Text(
                                    text = "Turning to ${page.label}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.dim
                                )
                            }
                        }

                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Could not load ${page.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.dim
                                )
                                TextButton(onClick = { retryNonce++ }) {
                                    Text("Retry Page", color = CoralAccent)
                                }
                            }
                        }
                    }
                }
                BookFolioFooter(
                    pageNumber = pageIdx + 1,
                    totalPages = pageCount,
                    progressPct = (pageIdx + 1).toFloat() / pageCount.coerceAtLeast(1),
                    palette = palette,
                    fontFamily = Literata
                )
            }
        }
    }
}

/**
 * Real-book UI for access-controlled (`X-Obfuscate`) borrowed books — visually and interactively
 * identical to BookNest's other books ([RealBookPaperSurface], [BookRunningHeader],
 * [BookFolioFooter], 3D spine-hinged page flips via [RealBookTurningSheetOverlay], tap/swipe
 * turns, double-tap/pinch zoom, auto-hiding top bar, and BookNest bottom scrubber).
 *
 * Uses Internet Archive's official bare BookReader inside a strictly URL-locked, zero-chrome
 * WebView strictly as the page-image viewport (never bypasses DRM, never traps Android Back).
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun ProtectedLendingRealBookContent(
    book: Book?,
    manifest: LendingBookManifest?,
    itemId: String,
    embedUrl: String,
    reloadNonce: Int,
    currentPage: Int,
    palette: ReaderPalette,
    isIaConnected: Boolean,
    isBorrowed: Boolean,
    isBorrowActionRunning: Boolean,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onBorrowClick: () -> Unit
) {
    val totalPages = (manifest?.totalPages ?: book?.pages ?: 100).coerceAtLeast(1)
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    val latestPage by rememberUpdatedState(safePage)
    val latestTotalPages by rememberUpdatedState(totalPages)
    val latestPalette by rememberUpdatedState(palette)
    val latestIsPageLocked by rememberUpdatedState(
        !isBorrowed && manifest?.pages?.getOrNull(safePage)?.viewable == false
    )
    val currentManifestPage = manifest?.pages?.getOrNull(safePage)
    val isPreviewOnlyTitle = manifest?.isPrintDisabledOnly == true && !isBorrowed
    val isPageLocked = !isBorrowed && currentManifestPage != null && !currentManifestPage.viewable
    val nextViewablePage = remember(manifest, safePage, isPageLocked) {
        if (!isPageLocked || manifest == null) null
        else manifest.pages.firstOrNull { it.index > safePage && it.viewable }?.index
    }
    val prevViewablePage = remember(manifest, safePage, isPageLocked) {
        if (!isPageLocked || manifest == null) null
        else manifest.pages.lastOrNull { it.index < safePage && it.viewable }?.index
    }

    var visualReady by remember(itemId, reloadNonce) { mutableStateOf(false) }
    var loadProgress by remember(itemId, reloadNonce) { mutableIntStateOf(10) }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    var scale by remember(itemId) { mutableFloatStateOf(1f) }
    var offset by remember(itemId) { mutableStateOf(Offset.Zero) }
    val flipProgress = remember { Animatable(0f) }
    var isDraggingFlip by remember(itemId) { mutableStateOf(false) }
    var dragFlipProgress by remember(itemId) { mutableFloatStateOf(0f) }
    var turningSnapshot by remember(itemId, reloadNonce) { mutableStateOf<ImageBitmap?>(null) }
    var turningPageIndex by remember(itemId, reloadNonce) { mutableIntStateOf(safePage) }
    val pageSnapshots = remember(itemId, reloadNonce) { mutableStateMapOf<Int, ImageBitmap>() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    fun captureCurrentPageSnapshot(pageIdx: Int): ImageBitmap? {
        val wv = webViewRef.value ?: return pageSnapshots[pageIdx]
        if (wv.width <= 16 || wv.height <= 16) return pageSnapshots[pageIdx]
        val bgArgb = latestPalette.page.toArgb()
        val captured = runCatching {
            val outW = (wv.width / 2).coerceAtLeast(1)
            val outH = (wv.height / 2).coerceAtLeast(1)
            val bmp = createBitmap(outW, outH, Bitmap.Config.RGB_565)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(bgArgb)
            canvas.scale(0.5f, 0.5f)
            wv.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
        if (captured != null) {
            pageSnapshots[pageIdx] = captured
            if (pageSnapshots.size > 4) {
                val furthest = pageSnapshots.keys.maxByOrNull { kotlin.math.abs(it - pageIdx) }
                if (furthest != null && furthest != pageIdx) pageSnapshots.remove(furthest)
            }
        }
        return captured ?: pageSnapshots[pageIdx]
    }

    fun jumpEngineToPage(wv: WebView?, targetPage: Int) {
        if (wv == null) return
        val safe = targetPage.coerceIn(0, latestTotalPages - 1)
        wv.evaluateJavascript(LendingBookReaderEngine.buildJumpToPageScript(safe), null)
    }

    fun injectRealBookSkin(wv: WebView?, targetPage: Int) {
        if (wv == null) return
        val activePalette = latestPalette
        val activePageHex = String.format("#%06X", 0xFFFFFF and activePalette.page.toArgb())
        val safe = targetPage.coerceIn(0, latestTotalPages - 1)
        wv.evaluateJavascript(
            LendingBookReaderEngine.buildSkinAndSyncScript(
                pageHex = activePageHex,
                isDark = activePalette.isDark,
                targetPage = safe
            ),
            null
        )
    }

    fun flipToPageDirect(target: Int) {
        val cur = latestPage
        val clamped = target.coerceIn(0, latestTotalPages - 1)
        if (clamped == cur) return
        val forward = clamped > cur
        scale = 1f
        offset = Offset.Zero
        val currentSnap = if (!latestIsPageLocked) captureCurrentPageSnapshot(cur) else null
        scope.launch {
            isDraggingFlip = false
            if (forward) {
                turningSnapshot = currentSnap
                turningPageIndex = cur
                flipProgress.snapTo(0.01f)
                onPageChanged(clamped)
                jumpEngineToPage(webViewRef.value, clamped)
                flipProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = SoftBookPageTapSpec
                )
                flipProgress.snapTo(0f)
                turningSnapshot = null
            } else {
                val cachedPrev = pageSnapshots[clamped]
                if (cachedPrev != null) {
                    turningSnapshot = cachedPrev
                    turningPageIndex = clamped
                    flipProgress.snapTo(0.99f)
                    onPageChanged(clamped)
                    jumpEngineToPage(webViewRef.value, clamped)
                    flipProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = SoftBookPageTapSpec
                    )
                    turningSnapshot = null
                } else {
                    turningSnapshot = currentSnap
                    turningPageIndex = cur
                    flipProgress.snapTo(0.01f)
                    onPageChanged(clamped)
                    jumpEngineToPage(webViewRef.value, clamped)
                    flipProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = SoftBookPageTapSpec
                    )
                    flipProgress.snapTo(0f)
                    turningSnapshot = null
                }
            }
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun flipToNextPage() {
        if (latestPage < latestTotalPages - 1) {
            flipToPageDirect(latestPage + 1)
        }
    }

    fun flipToPreviousPage() {
        if (latestPage > 0) {
            flipToPageDirect(latestPage - 1)
        }
    }

    // Re-apply BookNest paper/night tone immediately when user changes Aa appearance
    LaunchedEffect(palette, visualReady) {
        if (visualReady) {
            pageSnapshots.clear()
            injectRealBookSkin(webViewRef.value, safePage)
        }
    }

    // Keep WebView synced whenever currentPage changes via bottom scrubber or TOC bookmarks
    LaunchedEffect(safePage, visualReady) {
        val wv = webViewRef.value
        if (wv != null && visualReady) {
            jumpEngineToPage(wv, safePage)
        }
    }

    // Reload official bare BookReader immediately when borrow/return state changes
    LaunchedEffect(embedUrl, reloadNonce) {
        val wv = webViewRef.value
        if (wv != null && reloadNonce > 0) {
            runCatching { CookieManager.getInstance().flush() }
            pageSnapshots.clear()
            turningSnapshot = null
            visualReady = false
            wv.loadUrl(embedUrl)
        }
    }

    // Safety fallback so loading curtain never stays stuck if IA serves a canvas without <img> load
    LaunchedEffect(itemId, reloadNonce) {
        delay(4500L)
        if (!visualReady) {
            visualReady = true
            injectRealBookSkin(webViewRef.value, latestPage)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pageSnapshots.clear()
            turningSnapshot = null
            webViewRef.value?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.removeJavascriptInterface("BookNestBridge")
                    wv.destroy()
                }
            }
            webViewRef.value = null
        }
    }

    val effectiveFlipProgress = if (isDraggingFlip) dragFlipProgress else flipProgress.value

    RealBookPaperSurface(palette = palette) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                BookRunningHeader(
                    text = book?.title.orEmpty(),
                    palette = palette,
                    fontFamily = Literata
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Official IA BookReader viewport skinned strictly as a clean single page
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            ),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(palette.page.toArgb())
                                isVerticalScrollBarEnabled = false
                                isHorizontalScrollBarEnabled = false
                                // BookNest's native Compose gesture overlay handles flips, taps & zoom
                                setOnTouchListener { _, _ -> true }

                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                cm.setAcceptThirdPartyCookies(this, true)

                                setInitialScale(0)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    useWideViewPort = false
                                    loadWithOverviewMode = false
                                    builtInZoomControls = false
                                    displayZoomControls = false
                                    setSupportMultipleWindows(false)
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    mediaPlaybackRequiresUserGesture = true
                                }

                                addJavascriptInterface(
                                    object {
                                        @Suppress("unused")
                                        @JavascriptInterface
                                        fun onVisualPageReady() {
                                            post { visualReady = true }
                                        }
                                    },
                                    "BookNestBridge"
                                )

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                        if (newProgress >= 75) {
                                            injectRealBookSkin(view, latestPage)
                                        }
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val target = request?.url ?: return true
                                        if (!request.isForMainFrame) return false
                                        val host = target.host?.lowercase().orEmpty()
                                        val path = target.path?.lowercase().orEmpty()
                                        val lowerId = itemId.lowercase()
                                        val allowedOnArchive = (host == "archive.org" || host.endsWith(".archive.org")) &&
                                            (lowerId.isNotBlank() && path.contains(lowerId) ||
                                                path.contains("bookreader") ||
                                                path.contains("services/loans"))
                                        return !allowedOnArchive
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        injectRealBookSkin(view, latestPage)
                                    }
                                }

                                webViewRef.value = this
                                loadUrl(embedUrl)
                            }
                        },
                        update = { wv ->
                            wv.setBackgroundColor(palette.page.toArgb())
                        }
                    )

                    // Warm paper cover curtain until the actual scanned page finishes painting
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !visualReady && !isPageLocked,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.page),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(32.dp)
                            ) {
                                book?.let { currentBook ->
                                    Box(
                                        modifier = Modifier
                                            .width(100.dp)
                                            .aspectRatio(0.67f)
                                            .shadow(10.dp, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                    ) {
                                        val coverUrl = currentBook.bestCoverUrl("M")
                                        if (coverUrl != null) {
                                            SubcomposeAsyncImage(
                                                model = coverUrl,
                                                contentDescription = currentBook.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                                loading = { BookTypographicCover(currentBook) },
                                                error = { BookTypographicCover(currentBook) }
                                            )
                                        } else {
                                            BookTypographicCover(currentBook)
                                        }
                                    }
                                }
                                CircularProgressIndicator(
                                    color = CoralAccent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = "Opening page ${safePage + 1}… ($loadProgress%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.dim
                                )
                            }
                        }
                    }

                    // Smooth 120fps native real-book gesture layer (always active for swipes;
                    // stable pointerInput(itemId) so turning pages never interrupts gestures)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(itemId) {
                                detectTapGestures(
                                    onTap = { tapOffset ->
                                        if (latestIsPageLocked) {
                                            onToggleChrome()
                                        } else if (scale > 1.05f) {
                                            onToggleChrome()
                                        } else {
                                            val fracX = tapOffset.x / size.width.coerceAtLeast(1)
                                            when {
                                                fracX < 0.22f && latestPage > 0 -> flipToPreviousPage()
                                                fracX > 0.78f && latestPage < latestTotalPages - 1 -> flipToNextPage()
                                                else -> onToggleChrome()
                                            }
                                        }
                                    },
                                    onDoubleTap = {
                                        if (!latestIsPageLocked) {
                                            if (scale > 1.1f) {
                                                scale = 1f
                                                offset = Offset.Zero
                                            } else {
                                                scale = 2.2f
                                            }
                                        }
                                    }
                                )
                            }
                            .pointerInput(itemId) {
                                val velocityTracker = VelocityTracker()
                                var dragTotalX = 0f
                                var dragDirection = 0 // +1 next, -1 prev
                                var dragOriginPage = 0
                                var preSwitchedUnderneath = false

                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        velocityTracker.resetTracking()
                                        dragTotalX = 0f
                                        dragDirection = 0
                                        dragOriginPage = latestPage
                                        preSwitchedUnderneath = false
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        if (scale > 1.05f) {
                                            offset = Offset(offset.x + dragAmount, offset.y)
                                            change.consume()
                                            return@detectHorizontalDragGestures
                                        }
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragTotalX += dragAmount
                                        val widthPx = size.width.coerceAtLeast(1).toFloat()

                                        if (dragDirection == 0 && kotlin.math.abs(dragTotalX) > 6f) {
                                            dragDirection = if (dragTotalX < 0f) 1 else -1
                                            if (dragDirection == 1 && dragOriginPage < latestTotalPages - 1) {
                                                // Gently lift REAL current page while next page waits underneath
                                                val snap = if (!latestIsPageLocked) {
                                                    captureCurrentPageSnapshot(dragOriginPage)
                                                } else null
                                                turningSnapshot = snap
                                                turningPageIndex = dragOriginPage
                                                isDraggingFlip = true
                                                jumpEngineToPage(webViewRef.value, dragOriginPage + 1)
                                                preSwitchedUnderneath = true
                                            } else if (dragDirection == -1 && dragOriginPage > 0) {
                                                // Softly glide REAL previous page back over from the left spine
                                                if (!latestIsPageLocked) {
                                                    captureCurrentPageSnapshot(dragOriginPage)
                                                }
                                                val prev = dragOriginPage - 1
                                                val prevSnap = pageSnapshots[prev]
                                                turningSnapshot = prevSnap
                                                turningPageIndex = prev
                                                isDraggingFlip = true
                                            }
                                        }

                                        if (dragDirection == 1 && dragOriginPage < latestTotalPages - 1) {
                                            dragFlipProgress = (-dragTotalX / widthPx).coerceIn(0.01f, 0.99f)
                                            change.consume()
                                        } else if (dragDirection == -1 && dragOriginPage > 0) {
                                            dragFlipProgress = (1f - (dragTotalX / widthPx)).coerceIn(0.01f, 0.99f)
                                            change.consume()
                                        }
                                    },
                                    onDragEnd = {
                                        if (scale > 1.05f) return@detectHorizontalDragGestures
                                        val velocityX = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                                        val widthPx = size.width.coerceAtLeast(1).toFloat()
                                        val normVel = (-velocityX / widthPx).coerceIn(-3.5f, 3.5f)
                                        if (dragDirection == 1 && dragOriginPage < latestTotalPages - 1) {
                                            val prog = (-dragTotalX / widthPx).coerceIn(0f, 1f)
                                            val shouldTurn = prog > 0.09f || velocityX < -260f
                                            if (shouldTurn) {
                                                val next = (dragOriginPage + 1).coerceAtMost(latestTotalPages - 1)
                                                scope.launch {
                                                    flipProgress.snapTo(dragFlipProgress)
                                                    isDraggingFlip = false
                                                    onPageChanged(next)
                                                    if (!preSwitchedUnderneath) {
                                                        jumpEngineToPage(webViewRef.value, next)
                                                    }
                                                    flipProgress.animateTo(
                                                        targetValue = 1f,
                                                        animationSpec = SoftBookPageReleaseSpec,
                                                        initialVelocity = normVel.coerceAtLeast(0.4f)
                                                    )
                                                    flipProgress.snapTo(0f)
                                                    turningSnapshot = null
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else {
                                                scope.launch {
                                                    flipProgress.snapTo(dragFlipProgress)
                                                    isDraggingFlip = false
                                                    if (preSwitchedUnderneath) {
                                                        jumpEngineToPage(webViewRef.value, dragOriginPage)
                                                    }
                                                    flipProgress.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = SoftBookPageReleaseSpec,
                                                        initialVelocity = normVel
                                                    )
                                                    turningSnapshot = null
                                                }
                                            }
                                        } else if (dragDirection == -1 && dragOriginPage > 0) {
                                            val draggedFrac = (dragTotalX / widthPx).coerceIn(0f, 1f)
                                            val shouldTurn = draggedFrac > 0.09f || velocityX > 260f
                                            if (shouldTurn) {
                                                val prev = (dragOriginPage - 1).coerceAtLeast(0)
                                                scope.launch {
                                                    flipProgress.snapTo(dragFlipProgress)
                                                    isDraggingFlip = false
                                                    onPageChanged(prev)
                                                    jumpEngineToPage(webViewRef.value, prev)
                                                    flipProgress.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = SoftBookPageReleaseSpec,
                                                        initialVelocity = normVel.coerceAtMost(-0.4f)
                                                    )
                                                    turningSnapshot = null
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else {
                                                scope.launch {
                                                    flipProgress.snapTo(dragFlipProgress)
                                                    isDraggingFlip = false
                                                    flipProgress.animateTo(
                                                        targetValue = 1f,
                                                        animationSpec = SoftBookPageReleaseSpec,
                                                        initialVelocity = normVel
                                                    )
                                                    flipProgress.snapTo(0f)
                                                    turningSnapshot = null
                                                }
                                            }
                                        } else {
                                            isDraggingFlip = false
                                            turningSnapshot = null
                                        }
                                    },
                                    onDragCancel = {
                                        isDraggingFlip = false
                                        if (preSwitchedUnderneath) {
                                            jumpEngineToPage(webViewRef.value, dragOriginPage)
                                        }
                                        turningSnapshot = null
                                        scope.launch { flipProgress.snapTo(0f) }
                                    }
                                )
                            }
                            .pointerInput(itemId) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        if (!latestIsPageLocked) {
                                            val pointerCount = event.changes.count { it.pressed }
                                            if (pointerCount >= 2 || scale > 1.05f) {
                                                val zoom = event.calculateZoom()
                                                val pan = event.calculatePan()
                                                val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                                                scale = nextScale
                                                offset = if (nextScale > 1.05f) offset + pan else Offset.Zero
                                                if (pointerCount >= 2 || nextScale > 1.05f) {
                                                    event.changes.forEach { it.consume() }
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    )

                    // Native editorial sheet when on an omitted preview page (sits above WebView
                    // while still letting horizontal swipes on the sheet background turn pages)
                    if (isPageLocked && manifest != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.page),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                book?.let { currentBook ->
                                    Box(
                                        modifier = Modifier
                                            .width(92.dp)
                                            .aspectRatio(0.67f)
                                            .shadow(10.dp, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                    ) {
                                        val coverUrl = currentBook.bestCoverUrl("M")
                                        if (coverUrl != null) {
                                            SubcomposeAsyncImage(
                                                model = coverUrl,
                                                contentDescription = currentBook.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                                loading = { BookTypographicCover(currentBook) },
                                                error = { BookTypographicCover(currentBook) }
                                            )
                                        } else {
                                            BookTypographicCover(currentBook)
                                        }
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = CoralAccent.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = CoralAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (isPreviewOnlyTitle) {
                                                "LIMITED PREVIEW · PAGE OMITTED"
                                            } else {
                                                "BORROW TO UNLOCK FULL BOOK"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = CoralAccent
                                        )
                                    }
                                }

                                Text(
                                    text = when {
                                        isPreviewOnlyTitle -> "This page is omitted in the preview"
                                        !isIaConnected -> "Sign in to read every page"
                                        else -> "Borrow this book to keep reading"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = Literata),
                                    color = palette.ink,
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = if (isPreviewOnlyTitle) {
                                        "Internet Archive only provides ${manifest.viewablePages} preview pages of ${manifest.totalPages} for this title — the publisher restricted full public borrowing to print-disabled patrons."
                                    } else {
                                        "Free preview includes ${manifest.viewablePages} of ${manifest.totalPages} pages. " +
                                            "Choose how long to borrow (default 1 Day) — BookNest returns it automatically when time ends."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.dim,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(4.dp))

                                if (isPreviewOnlyTitle) {
                                    if (nextViewablePage != null) {
                                        BookNestSolidButton(
                                            text = "Next Preview Page (Page ${nextViewablePage + 1})",
                                            onClick = { flipToPageDirect(nextViewablePage) },
                                            modifier = Modifier.fillMaxWidth(0.84f)
                                        )
                                    }
                                    if (prevViewablePage != null) {
                                        TextButton(onClick = { flipToPageDirect(prevViewablePage) }) {
                                            Text(
                                                text = "Back to Page ${prevViewablePage + 1}",
                                                color = CoralAccent,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                } else if (isBorrowActionRunning) {
                                    CircularProgressIndicator(
                                        color = CoralAccent,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    BookNestSolidButton(
                                        text = if (!isIaConnected) "Sign In & Borrow (1 Day)" else "Choose Borrow Duration",
                                        onClick = onBorrowClick,
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    )
                                    if (prevViewablePage != null) {
                                        TextButton(onClick = { flipToPageDirect(prevViewablePage) }) {
                                            Text(
                                                text = "Back to Page ${prevViewablePage + 1}",
                                                color = palette.dim
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                BookFolioFooter(
                    pageNumber = safePage + 1,
                    totalPages = totalPages,
                    progressPct = (safePage + 1).toFloat() / totalPages.coerceAtLeast(1),
                    palette = palette,
                    fontFamily = Literata
                )
            }

            // 3D spine-hinged real-page flip sheet + directional cast shadow showing the ACTUAL turning page
            RealBookTurningSheetOverlay(
                progress = effectiveFlipProgress,
                palette = palette,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
                ) {
                    BookRunningHeader(
                        text = book?.title.orEmpty(),
                        palette = palette,
                        fontFamily = Literata
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        turningSnapshot?.let { snap ->
                            Image(
                                bitmap = snap,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    BookFolioFooter(
                        pageNumber = turningPageIndex + 1,
                        totalPages = totalPages,
                        progressPct = (turningPageIndex + 1).toFloat() / totalPages.coerceAtLeast(1),
                        palette = palette,
                        fontFamily = Literata
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingDictionaryCard(
    popup: DictionaryPopupState,
    onDismiss: () -> Unit,
    onHighlightPassage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceWhite,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = popup.entry?.word ?: popup.word,
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    if (!popup.entry?.phonetic.isNullOrBlank()) {
                        Text(
                            text = popup.entry?.phonetic.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close dictionary", tint = InkSecondary, modifier = Modifier.size(18.dp))
                }
            }

            if (popup.isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = CoralAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text("Looking up definition...", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
            } else if (popup.entry == null) {
                Text(
                    text = "No dictionary entry found for \"${popup.word}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            } else {
                popup.entry.meanings.take(2).forEach { meaning ->
                    Text(
                        text = meaning.partOfSpeech,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CoralAccent
                    )
                    meaning.definitions.take(2).forEach { def ->
                        Text(
                            text = "• $def",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary
                        )
                    }
                }
                Text(
                    text = "Source: ${popup.entry.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }

            HorizontalDivider(color = InputFill)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalDark,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onHighlightPassage)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Highlight, contentDescription = null, tint = CoralAccent, modifier = Modifier.size(16.dp))
                        Text("Highlight passage", style = MaterialTheme.typography.labelMedium, color = SurfaceWhite)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HighlightEditorSheet(
    paragraph: BookParagraph,
    onDismiss: () -> Unit,
    onSave: (colorKey: String, note: String) -> Unit
) {
    var selectedColor by remember { mutableStateOf(HighlightColor.CORAL) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Highlight Passage", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = selectedColor.lightFill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = paragraph.text.take(180) + if (paragraph.text.length > 180) "…" else "",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = Literata),
                    color = InkPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HighlightColor.entries.forEach { hc ->
                    val chosen = hc == selectedColor
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(hc.swatch)
                            .border(if (chosen) 3.dp else 0.dp, if (chosen) CharcoalDark else Color.Transparent, CircleShape)
                            .clickable { selectedColor = hc }
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Add a note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            BookNestSolidButton(
                text = "Save Highlight",
                onClick = { onSave(selectedColor.key, note) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceBottomSheet(
    prefs: ReaderPreferences,
    isScanMode: Boolean,
    onToneChange: (ReaderTone) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onFontFaceChange: (ReaderFontFace) -> Unit,
    onScrollModeChange: (Boolean) -> Unit,
    onLanguageChange: (BookLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Reading Appearance", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)

            // Theme Swatches: White, Paper, Night
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderTone.entries.forEach { tone ->
                    val pal = tone.palette()
                    val selected = prefs.tone == tone
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = pal.page,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) CoralAccent else InputFill,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToneChange(tone) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tone.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = pal.ink
                            )
                        }
                    }
                }
            }

            // Book Edition Language selector (applies across text, scanned, and borrowed books)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Book language", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                    Text(prefs.language.label, style = MaterialTheme.typography.labelMedium, color = CoralAccent)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BookLanguage.entries, key = { it.code }) { lang ->
                        val selected = prefs.language == lang
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) CharcoalDark else InputFill,
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onLanguageChange(lang) }
                        ) {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) SurfaceWhite else InkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (!isScanMode) {
                // Font size controls
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Text size", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                        Text("${prefs.fontSizeSp} pt", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                    Slider(
                        value = prefs.fontSizeSp.toFloat(),
                        onValueChange = { onFontSizeChange(it.toInt()) },
                        valueRange = 14f..26f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = CoralAccent,
                            activeTrackColor = CoralAccent,
                            inactiveTrackColor = InputFill
                        )
                    )
                }

                // Typeface
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReaderFontFace.entries.forEach { face ->
                        val selected = prefs.fontFace == face
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) CharcoalDark else InputFill,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onFontFaceChange(face) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = face.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = if (face == ReaderFontFace.SERIF) Literata else PlusJakartaSans
                                    ),
                                    color = if (selected) SurfaceWhite else InkPrimary
                                )
                            }
                        }
                    }
                }

                // Real-Book Page Flip vs Scroll toggle
                SegmentedPillBar(
                    options = listOf("Page Flip", "Continuous Scroll"),
                    selectedIndex = if (prefs.scrollMode) 1 else 0,
                    onSelect = { onScrollModeChange(it == 1) }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderContentsSheet(
    state: ReaderUiState,
    onSelectChapter: (Int) -> Unit,
    onSelectScanPage: (Int) -> Unit,
    onSelectPdfPage: (Int) -> Unit,
    onSelectLendingPage: (Int) -> Unit,
    onDeleteHighlight: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SegmentedPillBar(
                options = listOf("Chapters", "Highlights", "Bookmarks"),
                selectedIndex = tab,
                onSelect = { tab = it }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (tab) {
                    0 -> {
                        val chapters = state.parsedText?.chapters.orEmpty()
                        if (chapters.isEmpty()) {
                            item {
                                Text(
                                    text = when (state.mode) {
                                        ReaderMode.PDF -> "Use the scrubber below to jump between textbook pages."
                                        ReaderMode.LENDING -> "Use the scrubber below to jump between book pages."
                                        else -> "Use the scrubber below to jump between scanned pages."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else {
                            items(chapters, key = { it.index }) { ch ->
                                val active = ch.index == state.currentChapterIndex
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) CharcoalDark else InputFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectChapter(ch.index) }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                        Text(
                                            text = ch.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (active) SurfaceWhite else InkPrimary
                                        )
                                        ch.subtitle?.let { sub ->
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (active) SurfaceWhite.copy(alpha = 0.72f) else InkSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (state.highlights.isEmpty()) {
                            item {
                                Text(
                                    "Long-press any paragraph while reading to highlight it and add notes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else {
                            items(state.highlights, key = { it.id }) { hl ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = HighlightColor.fromKey(hl.colorKey).lightFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectChapter(hl.chapterIndex) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = hl.selectedText,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = Literata),
                                                color = InkPrimary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (hl.note.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = hl.note,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = InkSecondary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteHighlight(hl.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete highlight", tint = InkSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (state.bookmarks.isEmpty()) {
                            item {
                                Text(
                                    "Tap the bookmark icon at the top right to save your place.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else {
                            items(state.bookmarks, key = { it.id }) { bm: ReadingBookmark ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = InputFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            when (bm.mode) {
                                                ReaderMode.TEXT -> onSelectChapter(bm.chapterIndex)
                                                ReaderMode.SCAN -> onSelectScanPage(bm.scanPage)
                                                ReaderMode.PDF -> onSelectPdfPage(bm.scanPage)
                                                ReaderMode.LENDING -> onSelectLendingPage(bm.scanPage)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bm.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark", tint = InkSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun paginateParagraphs(paragraphs: List<BookParagraph>, maxChars: Int): List<List<BookParagraph>> {
    if (paragraphs.isEmpty()) return listOf(emptyList())
    val pages = mutableListOf<List<BookParagraph>>()
    var current = mutableListOf<BookParagraph>()
    var charCount = 0

    for (p in paragraphs) {
        val len = p.text.length + 60
        if (current.isNotEmpty() && charCount + len > maxChars) {
            pages += current
            current = mutableListOf()
            charCount = 0
        }
        current += p
        charCount += len
    }
    if (current.isNotEmpty()) pages += current
    return pages
}

private fun buildParagraphAnnotatedString(
    raw: String,
    highlightBg: Color?,
    dropCap: Boolean,
    fontSizeSp: Int
): AnnotatedString = buildAnnotatedString {
    val baseStyle = SpanStyle(background = highlightBg ?: Color.Transparent)
    val italicRegex = Regex("_([^_]{1,120})_")
    var cursor = 0
    var appliedDropCap = !dropCap

    fun appendSegment(seg: String, italic: Boolean) {
        if (seg.isEmpty()) return
        val style = baseStyle.copy(fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal)
        if (!appliedDropCap && seg.first().isLetter()) {
            appliedDropCap = true
            withStyle(style.copy(fontSize = (fontSizeSp + 10).sp, fontWeight = FontWeight.SemiBold)) {
                append(seg.first())
            }
            withStyle(style) { append(seg.substring(1)) }
        } else {
            withStyle(style) { append(seg) }
        }
    }

    italicRegex.findAll(raw).forEach { match ->
        if (match.range.first > cursor) {
            appendSegment(raw.substring(cursor, match.range.first), italic = false)
        }
        appendSegment(match.groupValues[1], italic = true)
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        appendSegment(raw.substring(cursor), italic = false)
    }
}

private fun extractWordAt(text: String, offset: Int): String {
    if (text.isEmpty()) return ""
    val safe = offset.coerceIn(0, text.lastIndex)
    var start = safe
    var end = safe
    while (start > 0 && (text[start - 1].isLetter() || text[start - 1] == '\'' || text[start - 1] == '-')) start--
    while (end < text.length && (text[end].isLetter() || text[end] == '\'' || text[end] == '-')) end++
    return text.substring(start, end)
}
