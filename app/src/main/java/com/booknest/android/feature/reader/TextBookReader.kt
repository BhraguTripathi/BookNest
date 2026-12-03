package com.booknest.android.feature.reader

import android.annotation.SuppressLint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.booknest.android.core.ui.VolumeKeyPagingRegistry
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.HighlightColor
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.PlusJakartaSans
import com.booknest.android.core.ui.theme.ReaderPalette
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.BookChapter
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.ReadingHighlight
import kotlinx.coroutines.launch

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun GutenbergTextReaderContent(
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
        DisposableEffect(Unit) {
            VolumeKeyPagingRegistry.activeListener = null
            onDispose { VolumeKeyPagingRegistry.activeListener = null }
        }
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
        // Real-Book Page-Flip Mode with adaptive Two-Page Spread on wide screens (>= 720.dp)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTwoPageSpread = maxWidth >= 720.dp
            val heightFactor = (maxHeight.value / 760f).coerceIn(0.72f, 1.35f)
            val charsPerPage = remember(prefs.fontSizeSp, heightFactor, isTwoPageSpread) {
                val base = 980f * heightFactor * (18f / prefs.fontSizeSp.toFloat())
                (if (isTwoPageSpread) base * 0.88f else base).toInt().coerceIn(440, 1380)
            }
            val pages: List<List<BookParagraph>> = remember(chapter.index, charsPerPage) {
                paginateParagraphs(chapter.paragraphs, charsPerPage)
            }
            val spreadCount = if (isTwoPageSpread) {
                ((pages.size + 1) / 2).coerceAtLeast(1)
            } else {
                pages.size
            }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { spreadCount })
            val scope = rememberCoroutineScope()

            LaunchedEffect(chapter.index, spreadCount, openChapterAtEnd) {
                val target = if (openChapterAtEnd) (spreadCount - 1).coerceAtLeast(0) else 0
                pagerState.scrollToPage(target)
                val logicalPage = if (isTwoPageSpread) (target * 2).coerceAtMost(pages.lastIndex) else target
                onPageChanged(logicalPage, pages.size)
                if (openChapterAtEnd) onChapterEndConsumed()
            }
            LaunchedEffect(pagerState.currentPage, spreadCount, isTwoPageSpread) {
                val logicalPage = if (isTwoPageSpread) {
                    (pagerState.currentPage * 2).coerceAtMost(pages.lastIndex)
                } else {
                    pagerState.currentPage
                }
                onPageChanged(logicalPage, pages.size)
            }

            fun turnNext(): Boolean {
                return if (pagerState.currentPage < spreadCount - 1) {
                    scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                    true
                } else if (hasNextChapter) {
                    onNextChapter()
                    true
                } else false
            }

            fun turnPrevious(): Boolean {
                return if (pagerState.currentPage > 0) {
                    scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                    true
                } else if (hasPrevChapter) {
                    onPrevChapter(true)
                    true
                } else false
            }

            DisposableEffect(prefs.volumeKeyPaging, spreadCount, hasNextChapter, hasPrevChapter) {
                if (prefs.volumeKeyPaging) {
                    VolumeKeyPagingRegistry.activeListener = VolumeKeyPagingRegistry.Listener(
                        onPreviousPage = ::turnPrevious,
                        onNextPage = ::turnNext
                    )
                } else {
                    VolumeKeyPagingRegistry.activeListener = null
                }
                onDispose {
                    VolumeKeyPagingRegistry.activeListener = null
                }
            }

            RealBookPageFlipPager(
                pagerState = pagerState,
                palette = palette,
                modifier = Modifier.fillMaxSize()
            ) { spreadIdx ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isTwoPageSpread) {
                        val leftIdx = spreadIdx * 2
                        val rightIdx = leftIdx + 1
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            SingleTextBookSheet(
                                bookTitle = bookTitle,
                                chapter = chapter,
                                pageIdx = leftIdx,
                                totalPages = pages.size,
                                pageParas = pages.getOrElse(leftIdx) { emptyList() },
                                bookProgressPct = bookProgressPct,
                                prefs = prefs,
                                palette = palette,
                                fontFamily = fontFamily,
                                highlightByPara = highlightByPara,
                                showChapterFooter = leftIdx == pages.lastIndex,
                                hasPrevChapter = hasPrevChapter,
                                hasNextChapter = hasNextChapter,
                                onPrevChapter = { onPrevChapter(true) },
                                onNextChapter = {
                                    onNextChapter()
                                    scope.launch { pagerState.scrollToPage(0) }
                                },
                                onWordTapped = onWordTapped,
                                onParagraphLongPressed = onParagraphLongPressed,
                                onToggleChrome = onToggleChrome,
                                modifier = Modifier.weight(1f)
                            )

                            // Center open-book binding crease
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(12.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = if (palette.isDark) 0.30f else 0.08f),
                                                palette.edge.copy(alpha = 0.75f),
                                                Color.Black.copy(alpha = if (palette.isDark) 0.25f else 0.06f)
                                            )
                                        )
                                    )
                            )

                            if (rightIdx < pages.size) {
                                SingleTextBookSheet(
                                    bookTitle = bookTitle,
                                    chapter = chapter,
                                    pageIdx = rightIdx,
                                    totalPages = pages.size,
                                    pageParas = pages[rightIdx],
                                    bookProgressPct = bookProgressPct,
                                    prefs = prefs,
                                    palette = palette,
                                    fontFamily = fontFamily,
                                    highlightByPara = highlightByPara,
                                    showChapterFooter = rightIdx == pages.lastIndex,
                                    hasPrevChapter = hasPrevChapter,
                                    hasNextChapter = hasNextChapter,
                                    onPrevChapter = { onPrevChapter(true) },
                                    onNextChapter = {
                                        onNextChapter()
                                        scope.launch { pagerState.scrollToPage(0) }
                                    },
                                    onWordTapped = onWordTapped,
                                    onParagraphLongPressed = onParagraphLongPressed,
                                    onToggleChrome = onToggleChrome,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    } else {
                        val pageIdx = spreadIdx
                        SingleTextBookSheet(
                            bookTitle = bookTitle,
                            chapter = chapter,
                            pageIdx = pageIdx,
                            totalPages = pages.size,
                            pageParas = pages[pageIdx],
                            bookProgressPct = bookProgressPct,
                            prefs = prefs,
                            palette = palette,
                            fontFamily = fontFamily,
                            highlightByPara = highlightByPara,
                            showChapterFooter = pageIdx == pages.lastIndex,
                            hasPrevChapter = hasPrevChapter,
                            hasNextChapter = hasNextChapter,
                            onPrevChapter = { onPrevChapter(true) },
                            onNextChapter = {
                                onNextChapter()
                                scope.launch { pagerState.scrollToPage(0) }
                            },
                            onWordTapped = onWordTapped,
                            onParagraphLongPressed = onParagraphLongPressed,
                            onToggleChrome = onToggleChrome,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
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
                                onClick = { turnPrevious() }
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
                                onClick = { turnNext() }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleTextBookSheet(
    bookTitle: String,
    chapter: BookChapter,
    pageIdx: Int,
    totalPages: Int,
    pageParas: List<BookParagraph>,
    bookProgressPct: Float,
    prefs: ReaderPreferences,
    palette: ReaderPalette,
    fontFamily: FontFamily,
    highlightByPara: Map<Int, ReadingHighlight>,
    showChapterFooter: Boolean,
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onWordTapped: (String, BookParagraph) -> Unit,
    onParagraphLongPressed: (BookParagraph) -> Unit,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(start = 28.dp, end = 26.dp, top = 14.dp, bottom = 14.dp)
    ) {
        BookRunningHeader(
            text = if (pageIdx == 0) bookTitle else chapter.label,
            palette = palette,
            fontFamily = fontFamily
        )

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

            if (showChapterFooter) {
                Spacer(Modifier.height(10.dp))
                ChapterNavFooter(
                    hasPrev = hasPrevChapter,
                    hasNext = hasNextChapter,
                    palette = palette,
                    onPrev = onPrevChapter,
                    onNext = onNextChapter
                )
            }
        }

        BookFolioFooter(
            pageNumber = pageIdx + 1,
            totalPages = totalPages,
            progressPct = bookProgressPct,
            palette = palette,
            fontFamily = fontFamily
        )
    }
}

@Composable
internal fun BookRunningHeader(
    text: String,
    palette: ReaderPalette,
    fontFamily: FontFamily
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
internal fun BookFolioFooter(
    pageNumber: Int,
    totalPages: Int,
    progressPct: Float?,
    palette: ReaderPalette,
    fontFamily: FontFamily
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
    fontFamily: FontFamily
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
    fontFamily: FontFamily,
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

internal fun paginateParagraphs(paragraphs: List<BookParagraph>, maxChars: Int): List<List<BookParagraph>> {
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

internal fun buildParagraphAnnotatedString(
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

internal fun extractWordAt(text: String, offset: Int): String {
    if (text.isEmpty()) return ""
    val safe = offset.coerceIn(0, text.lastIndex)
    var start = safe
    var end = safe
    while (start > 0 && (text[start - 1].isLetter() || text[start - 1] == '\'' || text[start - 1] == '-')) start--
    while (end < text.length && (text[end].isLetter() || text[end] == '\'' || text[end] == '-')) end++
    return text.substring(start, end)
}
