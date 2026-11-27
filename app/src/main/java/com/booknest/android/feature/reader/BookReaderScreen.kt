package com.booknest.android.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.core.ui.components.BookNestSolidButton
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
import com.booknest.android.data.model.BookChapter
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.ReadingBookmark
import com.booknest.android.data.model.ReadingHighlight
import kotlinx.coroutines.launch

@Composable
fun BookReaderScreen(
    onClose: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = state.prefs.tone.palette()

    var showChrome by remember { mutableStateOf(true) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }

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
                    chapter = state.currentChapter!!,
                    prefs = state.prefs,
                    palette = palette,
                    chapterHighlights = state.highlights.filter { it.chapterIndex == state.currentChapterIndex },
                    hasPrevChapter = state.currentChapterIndex > 0,
                    hasNextChapter = state.currentChapterIndex < (state.parsedText?.chapters?.lastIndex ?: 0),
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onChapterPageChanged,
                    onNextChapter = { viewModel.nextChapter() },
                    onPrevChapter = { viewModel.previousChapter() },
                    onWordTapped = viewModel::lookupWord,
                    onParagraphLongPressed = viewModel::openHighlightEditor
                )
            }

            state.mode == ReaderMode.SCAN && state.scanManifest != null -> {
                IiifScanReaderContent(
                    manifest = state.scanManifest!!,
                    currentPage = state.currentScanPage,
                    isNightMode = palette.isDark,
                    palette = palette,
                    onToggleChrome = { showChrome = !showChrome },
                    onPageChanged = viewModel::onScanPageChanged
                )
            }
        }

        // Top Reader Bar (matches clean editorial Aa / Bookmark / Chapters header)
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = palette.page.copy(alpha = 0.96f),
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
                        val subtitle = if (state.mode == ReaderMode.TEXT) {
                            state.currentChapter?.label.orEmpty()
                        } else {
                            "Page ${state.currentScanPage + 1} of ${state.scanManifest?.pages?.size ?: 1}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.dim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            text = if (state.mode == ReaderMode.TEXT) {
                                "Page ${state.currentChapterPage + 1} of ${state.totalPagesInChapter}"
                            } else {
                                "Scan ${state.currentScanPage + 1} of ${state.scanManifest?.pages?.size ?: 1}"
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
            isScanMode = state.mode == ReaderMode.SCAN,
            onToneChange = viewModel::setTone,
            onFontSizeChange = viewModel::setFontSize,
            onFontFaceChange = viewModel::setFontFace,
            onScrollModeChange = viewModel::setScrollMode,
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
            onDeleteHighlight = viewModel::deleteHighlight,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDismiss = { showTocSheet = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GutenbergTextReaderContent(
    chapter: BookChapter,
    prefs: ReaderPreferences,
    palette: ReaderPalette,
    chapterHighlights: List<ReadingHighlight>,
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    onToggleChrome: () -> Unit,
    onPageChanged: (page: Int, total: Int) -> Unit,
    onNextChapter: () -> Unit,
    onPrevChapter: () -> Unit,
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
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.page)
                .verticalScroll(scrollState)
                .clickable(onClick = onToggleChrome)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 72.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChapterHeaderBlock(chapter = chapter, palette = palette, fontFamily = fontFamily)
            chapter.paragraphs.forEach { para ->
                ReaderParagraphBlock(
                    paragraph = para,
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
                onPrev = onPrevChapter,
                onNext = onNextChapter
            )
        }
    } else {
        // Paginated Page-Turn Mode (groups paragraphs cleanly into comfortable screen-sized pages)
        val charsPerPage = remember(prefs.fontSizeSp) {
            ((1150f * (18f / prefs.fontSizeSp.toFloat()))).toInt().coerceIn(550, 1500)
        }
        val pages: List<List<BookParagraph>> = remember(chapter.index, charsPerPage) {
            paginateParagraphs(chapter.paragraphs, charsPerPage)
        }
        val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
        val scope = rememberCoroutineScope()

        LaunchedEffect(chapter.index, pages.size) {
            pagerState.scrollToPage(0)
            onPageChanged(0, pages.size)
        }
        LaunchedEffect(pagerState.currentPage, pages.size) {
            onPageChanged(pagerState.currentPage, pages.size)
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .background(palette.page)
        ) { pageIdx ->
            val pageParas = pages[pageIdx]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 68.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (pageIdx == 0) {
                    ChapterHeaderBlock(chapter = chapter, palette = palette, fontFamily = fontFamily)
                }

                pageParas.forEach { para ->
                    ReaderParagraphBlock(
                        paragraph = para,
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
                    Spacer(Modifier.height(12.dp))
                    ChapterNavFooter(
                        hasPrev = hasPrevChapter,
                        hasNext = hasNextChapter,
                        palette = palette,
                        onPrev = onPrevChapter,
                        onNext = {
                            onNextChapter()
                            scope.launch { pagerState.scrollToPage(0) }
                        }
                    )
                }
            }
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
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = chapter.label.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
            color = CoralAccent
        )
        chapter.subtitle?.let { sub ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = sub,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    color = palette.ink
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("DEPRECATION")
@Composable
private fun ReaderParagraphBlock(
    paragraph: BookParagraph,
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
            text = "·  ·  ·",
            style = MaterialTheme.typography.titleMedium,
            color = palette.dim,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clickable(onClick = onTapBlank)
        )
        return
    }

    val hlColor = highlight?.let { HighlightColor.fromKey(it.colorKey).fillFor(palette.isDark) }
    val annotated = remember(paragraph.text, hlColor, palette.ink, paragraph.isOpeningDropCap, fontSizeSp) {
        buildParagraphAnnotatedString(
            raw = paragraph.text,
            highlightBg = hlColor,
            dropCap = paragraph.isOpeningDropCap,
            fontSizeSp = fontSizeSp
        )
    }

    val textStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.62f).sp,
        color = palette.ink,
        textAlign = if (paragraph.isVerse) TextAlign.Start else TextAlign.Start
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (paragraph.isVerse) 16.dp else 0.dp)
            .combinedClickable(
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
            .padding(top = 16.dp, bottom = 24.dp),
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

    LaunchedEffect(currentPage) {
        if (pagerState.currentPage != currentPage && currentPage in manifest.pages.indices) {
            pagerState.scrollToPage(currentPage)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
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

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) { pageIdx ->
        var scale by remember(pageIdx) { mutableFloatStateOf(1f) }
        var offset by remember(pageIdx) { mutableStateOf(Offset.Zero) }
        val page = manifest.pages[pageIdx]

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageIdx) {
                    detectTapGestures(
                        onTap = { onToggleChrome() },
                        onDoubleTap = {
                            if (scale > 1.1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.2f
                            }
                        }
                    )
                }
                .pointerInput(pageIdx) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                },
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

                // Page Turn vs Scroll toggle
                SegmentedPillBar(
                    options = listOf("Page Turn", "Continuous Scroll"),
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
                                    "Use the scrubber below to jump between scanned pages.",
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
                                            if (bm.mode == ReaderMode.TEXT) onSelectChapter(bm.chapterIndex)
                                            else onSelectScanPage(bm.scanPage)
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
