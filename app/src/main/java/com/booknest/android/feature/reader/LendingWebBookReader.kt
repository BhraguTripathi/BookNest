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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.core.ui.VolumeKeyPagingRegistry
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.BookTypographicCover
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.ReaderPalette
import com.booknest.android.data.model.Book
import com.booknest.android.data.repository.LendingBookManifest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private sealed interface LendingPageLoadState {
    data object Loading : LendingPageLoadState
    data class Loaded(val bitmap: Bitmap) : LendingPageLoadState
    data object Failed : LendingPageLoadState
}

@Composable
internal fun LendingRealBookReaderContent(
    book: Book?,
    manifest: LendingBookManifest,
    generation: Int,
    currentPage: Int,
    isNightMode: Boolean,
    volumeKeyPaging: Boolean,
    palette: ReaderPalette,
    isIaConnected: Boolean,
    isBorrowed: Boolean,
    isBorrowActionRunning: Boolean,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onBorrowClick: () -> Unit,
    onSwitchEditionClick: () -> Unit
) {
    val pageCount = manifest.totalPages.coerceAtLeast(1)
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
                                    scale = 2.25f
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
                                } else {
                                    BookNestSolidButton(
                                        text = if (!isIaConnected) "Sign In & Borrow (1 Day)" else "Choose Borrow Duration",
                                        onClick = onBorrowClick,
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    )
                                    TextButton(onClick = onSwitchEditionClick) {
                                        Text(
                                            text = "Switch Edition / Scan",
                                            color = CoralAccent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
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
 * [BookFolioFooter], soft page-turn overlay, tap/swipe/volume-key turns, and bounded zoom).
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal fun ProtectedLendingRealBookContent(
    book: Book?,
    manifest: LendingBookManifest?,
    itemId: String,
    embedUrl: String,
    reloadNonce: Int,
    currentPage: Int,
    volumeKeyPaging: Boolean,
    palette: ReaderPalette,
    isIaConnected: Boolean,
    isBorrowed: Boolean,
    isBorrowActionRunning: Boolean,
    onToggleChrome: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onBorrowClick: () -> Unit,
    onSwitchEditionClick: () -> Unit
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
                val furthest = pageSnapshots.keys.maxByOrNull { abs(it - pageIdx) }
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

    fun flipToNextPage(): Boolean {
        return if (latestPage < latestTotalPages - 1) {
            flipToPageDirect(latestPage + 1)
            true
        } else false
    }

    fun flipToPreviousPage(): Boolean {
        return if (latestPage > 0) {
            flipToPageDirect(latestPage - 1)
            true
        } else false
    }

    DisposableEffect(volumeKeyPaging, itemId) {
        if (volumeKeyPaging) {
            VolumeKeyPagingRegistry.activeListener = VolumeKeyPagingRegistry.Listener(
                onPreviousPage = ::flipToPreviousPage,
                onNextPage = ::flipToNextPage
            )
        } else {
            VolumeKeyPagingRegistry.activeListener = null
        }
        onDispose { VolumeKeyPagingRegistry.activeListener = null }
    }

    LaunchedEffect(palette, visualReady) {
        if (visualReady) {
            pageSnapshots.clear()
            injectRealBookSkin(webViewRef.value, safePage)
        }
    }

    LaunchedEffect(safePage, visualReady) {
        val wv = webViewRef.value
        if (wv != null && visualReady) {
            jumpEngineToPage(wv, safePage)
        }
    }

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

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(itemId) {
                                detectTapGestures(
                                    onTap = { tapOffset ->
                                        if (latestIsPageLocked || scale > 1.05f) {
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
                                                scale = 2.25f
                                            }
                                        }
                                    }
                                )
                            }
                            .pointerInput(itemId) {
                                val velocityTracker = VelocityTracker()
                                var dragTotalX = 0f
                                var dragDirection = 0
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
                                            offset = clampZoomPanOffset(
                                                Offset(offset.x + dragAmount, offset.y),
                                                scale,
                                                size.width,
                                                size.height
                                            )
                                            change.consume()
                                            return@detectHorizontalDragGestures
                                        }
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragTotalX += dragAmount
                                        val widthPx = size.width.coerceAtLeast(1).toFloat()

                                        if (dragDirection == 0 && abs(dragTotalX) > 6f) {
                                            dragDirection = if (dragTotalX < 0f) 1 else -1
                                            if (dragDirection == 1 && dragOriginPage < latestTotalPages - 1) {
                                                val snap = if (!latestIsPageLocked) {
                                                    captureCurrentPageSnapshot(dragOriginPage)
                                                } else null
                                                turningSnapshot = snap
                                                turningPageIndex = dragOriginPage
                                                isDraggingFlip = true
                                                jumpEngineToPage(webViewRef.value, dragOriginPage + 1)
                                                preSwitchedUnderneath = true
                                            } else if (dragDirection == -1 && dragOriginPage > 0) {
                                                if (!latestIsPageLocked) {
                                                    captureCurrentPageSnapshot(dragOriginPage)
                                                }
                                                val prev = dragOriginPage - 1
                                                turningSnapshot = pageSnapshots[prev]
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
                                                val nextScale = (scale * zoom).coerceIn(1f, 3.8f)
                                                scale = nextScale
                                                offset = clampZoomPanOffset(offset + pan, nextScale, size.width, size.height)
                                                if (pointerCount >= 2 || nextScale > 1.05f) {
                                                    event.changes.forEach { it.consume() }
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    )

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
                                        "Internet Archive only provides ${manifest.viewablePages} preview pages of ${manifest.totalPages} for this edition — try switching to another edition below."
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
                                    BookNestSolidButton(
                                        text = "Switch Edition / Scan",
                                        onClick = onSwitchEditionClick,
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    )
                                    if (nextViewablePage != null) {
                                        TextButton(onClick = { flipToPageDirect(nextViewablePage) }) {
                                            Text(
                                                text = "Next Preview Page (Page ${nextViewablePage + 1})",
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = onSwitchEditionClick) {
                                            Text(
                                                text = "Switch Edition",
                                                color = CoralAccent,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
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
                }

                BookFolioFooter(
                    pageNumber = safePage + 1,
                    totalPages = totalPages,
                    progressPct = (safePage + 1).toFloat() / totalPages.coerceAtLeast(1),
                    palette = palette,
                    fontFamily = Literata
                )
            }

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
