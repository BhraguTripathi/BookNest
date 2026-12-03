package com.booknest.android.feature.reader

import android.annotation.SuppressLint
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.core.ui.VolumeKeyPagingRegistry
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.ReaderPalette
import com.booknest.android.data.model.IiifManifest
import kotlinx.coroutines.launch

internal fun rememberNightInvertFilter(): ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -0.88f, 0f, 0f, 0f, 235f,
            0f, -0.88f, 0f, 0f, 232f,
            0f, 0f, -0.88f, 0f, 226f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

internal fun clampZoomPanOffset(
    rawOffset: Offset,
    scale: Float,
    widthPx: Int,
    heightPx: Int
): Offset {
    if (scale <= 1.04f) return Offset.Zero
    val maxX = ((widthPx * (scale - 1f)) / 2f).coerceAtLeast(0f)
    val maxY = ((heightPx * (scale - 1f)) / 2f).coerceAtLeast(0f)
    return Offset(
        x = rawOffset.x.coerceIn(-maxX, maxX),
        y = rawOffset.y.coerceIn(-maxY, maxY)
    )
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun IiifScanReaderContent(
    bookTitle: String,
    manifest: IiifManifest,
    currentPage: Int,
    isNightMode: Boolean,
    volumeKeyPaging: Boolean,
    palette: ReaderPalette,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTwoPageSpread = maxWidth >= 720.dp
        val spreadCount = if (isTwoPageSpread) {
            ((manifest.pages.size + 1) / 2).coerceAtLeast(1)
        } else {
            manifest.pages.size.coerceAtLeast(1)
        }
        val initialSpread = if (isTwoPageSpread) currentPage / 2 else currentPage
        val pagerState = rememberPagerState(
            initialPage = initialSpread.coerceIn(0, spreadCount - 1),
            pageCount = { spreadCount }
        )
        var activePageZoomed by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val nightInvertFilter = remember { rememberNightInvertFilter() }

        LaunchedEffect(currentPage, isTwoPageSpread) {
            val targetSpread = if (isTwoPageSpread) currentPage / 2 else currentPage
            if (pagerState.currentPage != targetSpread && targetSpread in 0 until spreadCount) {
                pagerState.scrollToPage(targetSpread)
            }
        }
        LaunchedEffect(pagerState.currentPage, isTwoPageSpread) {
            activePageZoomed = false
            val logicalPage = if (isTwoPageSpread) {
                (pagerState.currentPage * 2).coerceIn(0, manifest.pages.lastIndex)
            } else {
                pagerState.currentPage
            }
            onPageChanged(logicalPage)
        }

        DisposableEffect(volumeKeyPaging, spreadCount) {
            if (volumeKeyPaging) {
                VolumeKeyPagingRegistry.activeListener = VolumeKeyPagingRegistry.Listener(
                    onPreviousPage = {
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                            true
                        } else false
                    },
                    onNextPage = {
                        if (pagerState.currentPage < spreadCount - 1) {
                            scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                            true
                        } else false
                    }
                )
            } else {
                VolumeKeyPagingRegistry.activeListener = null
            }
            onDispose { VolumeKeyPagingRegistry.activeListener = null }
        }

        RealBookPageFlipPager(
            pagerState = pagerState,
            palette = palette,
            userScrollEnabled = !activePageZoomed,
            modifier = Modifier.fillMaxSize()
        ) { spreadIdx ->
            var scale by remember(spreadIdx) { mutableFloatStateOf(1f) }
            var offset by remember(spreadIdx) { mutableStateOf(Offset.Zero) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .pointerInput(spreadIdx, spreadCount) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                if (scale > 1.05f) {
                                    onToggleChrome()
                                } else {
                                    val fracX = tapOffset.x / size.width.coerceAtLeast(1)
                                    when {
                                        fracX < 0.22f && pagerState.currentPage > 0 ->
                                            scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                                        fracX > 0.78f && pagerState.currentPage < spreadCount - 1 ->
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
                                    scale = 2.35f
                                    activePageZoomed = true
                                }
                            }
                        )
                    }
                    .pointerInput(spreadIdx) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pointerCount = event.changes.count { it.pressed }
                                if (pointerCount >= 2 || scale > 1.05f) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val nextScale = (scale * zoom).coerceIn(1f, 3.8f)
                                    scale = nextScale
                                    activePageZoomed = nextScale > 1.05f
                                    offset = clampZoomPanOffset(offset + pan, nextScale, size.width, size.height)
                                    if (pointerCount >= 2 || nextScale > 1.05f) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            ) {
                if (isTwoPageSpread) {
                    val leftIdx = spreadIdx * 2
                    val rightIdx = leftIdx + 1
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    ) {
                        IiifSinglePageColumn(
                            bookTitle = bookTitle,
                            manifest = manifest,
                            pageIdx = leftIdx,
                            isNightMode = isNightMode,
                            nightInvertFilter = nightInvertFilter,
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(10.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.08f),
                                            palette.edge,
                                            Color.Black.copy(alpha = 0.06f)
                                        )
                                    )
                                )
                        )
                        if (rightIdx < manifest.pages.size) {
                            IiifSinglePageColumn(
                                bookTitle = bookTitle,
                                manifest = manifest,
                                pageIdx = rightIdx,
                                isNightMode = isNightMode,
                                nightInvertFilter = nightInvertFilter,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    IiifSinglePageColumn(
                        bookTitle = bookTitle,
                        manifest = manifest,
                        pageIdx = spreadIdx,
                        isNightMode = isNightMode,
                        nightInvertFilter = nightInvertFilter,
                        palette = palette,
                        imageModifier = Modifier.graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun IiifSinglePageColumn(
    bookTitle: String,
    manifest: IiifManifest,
    pageIdx: Int,
    isNightMode: Boolean,
    nightInvertFilter: ColorFilter,
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier
) {
    val page = manifest.pages[pageIdx]
    Column(
        modifier = modifier.padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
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
                model = page.imageUrlForWidth(1300),
                contentDescription = "Page ${page.label}",
                contentScale = ContentScale.Fit,
                colorFilter = if (isNightMode) nightInvertFilter else null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(imageModifier),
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

@Composable
internal fun PdfReaderContent(
    bookTitle: String,
    document: PdfBookDocument,
    currentPage: Int,
    isNightMode: Boolean,
    volumeKeyPaging: Boolean,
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
    val nightInvertFilter = remember { rememberNightInvertFilter() }

    LaunchedEffect(currentPage) {
        if (pagerState.currentPage != currentPage && currentPage in 0 until pageCount) {
            pagerState.scrollToPage(currentPage)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        activePageZoomed = false
        onPageChanged(pagerState.currentPage)
    }

    DisposableEffect(volumeKeyPaging, pageCount) {
        if (volumeKeyPaging) {
            VolumeKeyPagingRegistry.activeListener = VolumeKeyPagingRegistry.Listener(
                onPreviousPage = {
                    if (pagerState.currentPage > 0) {
                        scope.launch { pagerState.flipToPage(pagerState.currentPage - 1) }
                        true
                    } else false
                },
                onNextPage = {
                    if (pagerState.currentPage < pageCount - 1) {
                        scope.launch { pagerState.flipToPage(pagerState.currentPage + 1) }
                        true
                    } else false
                }
            )
        } else {
            VolumeKeyPagingRegistry.activeListener = null
        }
        onDispose { VolumeKeyPagingRegistry.activeListener = null }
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
                                scale = 2.35f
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
                                val nextScale = (scale * zoom).coerceIn(1f, 3.8f)
                                scale = nextScale
                                activePageZoomed = nextScale > 1.05f
                                offset = clampZoomPanOffset(offset + pan, nextScale, size.width, size.height)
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
