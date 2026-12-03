package com.booknest.android.feature.reader

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.booknest.android.core.ui.theme.ReaderPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Critically damped, gentle paper settle after finger release — zero snap, zero bounce. */
val SoftBookPageReleaseSpec: SpringSpec<Float> = spring(
    dampingRatio = 1.0f,
    stiffness = 140f
)

/** Unhurried, feather-soft paper glide for edge taps and page-turn buttons. */
val SoftBookPageTapSpec: TweenSpec<Float> = tween(
    durationMillis = 460,
    easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
)

/**
 * Physical book page-turning pager with a soft paper glide, delicate spine-hinged curl,
 * airy feathered shadow cast onto the revealed page underneath, warm paper grain, and
 * subtle haptic feedback when the page settles.
 */
@Composable
fun RealBookPageFlipPager(
    pagerState: PagerState,
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    beyondViewportPageCount: Int = 1,
    pageContent: @Composable BoxScope.(pageIndex: Int) -> Unit
) {
    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    var lastSettledPage by remember { mutableIntStateOf(pagerState.currentPage) }

    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != lastSettledPage) {
            lastSettledPage = pagerState.settledPage
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapPositionalThreshold = 0.16f,
        snapAnimationSpec = SoftBookPageReleaseSpec
    )

    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = beyondViewportPageCount,
        userScrollEnabled = userScrollEnabled,
        flingBehavior = flingBehavior,
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) { pageIdx ->
        val pageOffset = pagerState.getOffsetDistanceInPages(pageIdx)

        // Turning top page (pageOffset in [-1, 0]) glides softly above the next page,
        // while the incoming page (pageOffset in (0, 1]) rests calmly underneath.
        val pageZIndex = when {
            pageOffset <= 0f && pageOffset > -1f -> 2f + pageOffset
            pageOffset > 0f && pageOffset < 1f -> 1f - pageOffset
            else -> 0f
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(pageZIndex)
                .graphicsLayer {
                    val width = size.width
                    if (pageOffset <= -1f || pageOffset >= 1f) {
                        alpha = 0f
                    } else if (pageOffset <= 0f) {
                        // Top page gliding smoothly to the left with a soft paper lift & gentle curl
                        val progress = (-pageOffset).coerceIn(0f, 1f)
                        val liftCurve = sin(progress * PI).toFloat()
                        // Retain 82% natural horizontal glide while curving softly toward the left spine
                        translationX = -width * pageOffset * 0.18f
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        cameraDistance = 32f * density
                        rotationY = -progress * 20f
                        scaleY = 1f - (liftCurve * 0.006f)
                        // Stay crisp and solid, feathering softly only at the very end
                        alpha = ((1f - progress) / 0.24f).coerceIn(0f, 1f)
                    } else {
                        // Underlying page resting peacefully as the top sheet glides off it
                        translationX = -width * pageOffset
                        val reveal = (1f - pageOffset).coerceIn(0f, 1f)
                        val softSettleScale = 0.990f + 0.010f * reveal
                        scaleX = softSettleScale
                        scaleY = softSettleScale
                        alpha = 0.94f + 0.06f * reveal
                    }
                }
                .drawWithContent {
                    drawContent()

                    if (pageOffset < 0f && pageOffset > -1f) {
                        // Feather-soft paper sheen & delicate curved rim shading on the lifting sheet
                        val progress = (-pageOffset).coerceIn(0f, 1f)
                        val curve = sin(progress * PI).toFloat()
                        if (curve > 0.008f) {
                            val sheenAlpha = if (palette.isDark) 0.035f else 0.09f
                            val rimAlpha = if (palette.isDark) 0.16f else 0.075f
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.035f * curve),
                                        0.48f to Color.Transparent,
                                        0.84f to Color.White.copy(alpha = sheenAlpha * curve),
                                        0.96f to Color.Black.copy(alpha = rimAlpha * 0.55f * curve),
                                        1.0f to Color.Black.copy(alpha = rimAlpha * curve)
                                    )
                                )
                            )
                        }
                        // Whisper-thin paper rim edge along the lifting right border
                        val edgePx = 1.dp.toPx()
                        drawRect(
                            color = palette.edge.copy(alpha = (curve * 0.65f).coerceIn(0f, 0.55f)),
                            topLeft = Offset(size.width - edgePx, 0f),
                            size = Size(edgePx, size.height)
                        )
                    } else if (pageOffset > 0f && pageOffset < 1f) {
                        // Wide, airy, feather-soft paper shadow sweeping smoothly across the revealed page
                        val turnProgress = (1f - pageOffset).coerceIn(0f, 1f)
                        val shadowIntensity = sin(turnProgress * PI).toFloat()
                        val liftedEdgeX = (size.width * (1f - turnProgress * 0.86f))
                            .coerceIn(0f, size.width)
                        val shadowSpan = (size.width * 0.36f).coerceAtLeast(48.dp.toPx())
                        val maxShadowAlpha = if (palette.isDark) 0.24f else 0.13f

                        val shadowStart = (liftedEdgeX - shadowSpan * 0.14f).coerceAtLeast(0f)
                        val shadowEnd = (liftedEdgeX + shadowSpan).coerceAtMost(size.width)
                        if (shadowEnd > shadowStart + 1f && shadowIntensity > 0.008f) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = maxShadowAlpha * shadowIntensity),
                                        0.28f to Color.Black.copy(alpha = maxShadowAlpha * 0.45f * shadowIntensity),
                                        0.62f to Color.Black.copy(alpha = maxShadowAlpha * 0.14f * shadowIntensity),
                                        1.0f to Color.Transparent
                                    ),
                                    startX = shadowStart,
                                    endX = shadowEnd
                                ),
                                topLeft = Offset(shadowStart, 0f),
                                size = Size(shadowEnd - shadowStart, size.height)
                            )
                        }
                    }
                }
        ) {
            RealBookPaperSurface(palette = palette) {
                pageContent(pageIdx)
            }
        }
    }
}

/**
 * Physical paper sheet backdrop with subtle warm paper sheen, left binding spine crease,
 * and a delicate right-hand stacked page-block edge.
 */
@Composable
fun RealBookPaperSurface(
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val grainDots = remember {
        // Deterministic subtle paper fiber specks (cached once, zero allocations per frame)
        List(72) { idx ->
            val x = ((idx * 37 + 13) % 100) / 100f
            val y = ((idx * 61 + 29) % 100) / 100f
            val r = if (idx % 3 == 0) 1.1f else 0.7f
            Triple(x, y, r)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.page)
    ) {
        // Subtle organic paper texture + book spine shadow + right stacked page edges
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spineWidth = 20.dp.toPx()
            val edgeStackWidth = 5.dp.toPx()
            val spineShadowAlpha = if (palette.isDark) 0.28f else 0.085f

            // Subtle warm page illumination (gently brighter toward center like a curved sheet)
            if (!palette.isDark) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF000000).copy(alpha = 0.035f),
                            0.12f to Color.Transparent,
                            0.55f to Color(0xFFFFFFFF).copy(alpha = 0.07f),
                            0.94f to Color.Transparent,
                            1.0f to Color(0xFF000000).copy(alpha = 0.025f)
                        )
                    )
                )
            }

            // Ultra-subtle paper grain specks
            val grainColor = if (palette.isDark) {
                Color.White.copy(alpha = 0.016f)
            } else {
                Color(0xFF6B5B45).copy(alpha = 0.028f)
            }
            for ((nx, ny, radius) in grainDots) {
                drawCircle(
                    color = grainColor,
                    radius = radius.dp.toPx(),
                    center = Offset(nx * size.width, ny * size.height)
                )
            }

            // Left book-spine binding gutter shadow
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = spineShadowAlpha),
                        0.28f to Color.Black.copy(alpha = spineShadowAlpha * 0.40f),
                        0.68f to Color.Black.copy(alpha = spineShadowAlpha * 0.10f),
                        1.0f to Color.Transparent
                    ),
                    startX = 0f,
                    endX = spineWidth
                ),
                topLeft = Offset.Zero,
                size = Size(spineWidth, size.height)
            )

            // Crisp binding crease line near left spine
            drawLine(
                color = palette.edge.copy(alpha = if (palette.isDark) 0.30f else 0.48f),
                start = Offset(2.dp.toPx(), 0f),
                end = Offset(2.dp.toPx(), size.height),
                strokeWidth = 1.dp.toPx()
            )

            // Delicate stacked-pages fore-edge on the right rim (suggests remaining pages beneath)
            val stackStart = size.width - edgeStackWidth
            drawRect(
                color = palette.background.copy(alpha = 0.85f),
                topLeft = Offset(stackStart, 0f),
                size = Size(edgeStackWidth, size.height)
            )
            val linePositions = floatArrayOf(0.20f, 0.50f, 0.78f)
            for (frac in linePositions) {
                val lx = stackStart + edgeStackWidth * frac
                drawLine(
                    color = palette.edge.copy(alpha = if (palette.isDark) 0.48f else 0.72f),
                    start = Offset(lx, 0f),
                    end = Offset(lx, size.height),
                    strokeWidth = 0.75.dp.toPx()
                )
            }
        }

        content()
    }
}

/**
 * Helper to softly glide a real-book page to a target page.
 */
suspend fun PagerState.flipToPage(targetPage: Int) {
    val clamped = targetPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    if (abs(clamped - currentPage) <= 1) {
        animateScrollToPage(
            page = clamped,
            animationSpec = SoftBookPageTapSpec
        )
    } else {
        scrollToPage(clamped)
    }
}

/**
 * Reusable soft paper-glide + gentle spine-curl sheet overlay matching the exact motion
 * and feather-soft lighting of [RealBookPageFlipPager]. Used when a single-viewport
 * renderer (such as a protected lending canvas) turns pages inside BookNest's real-book UI.
 *
 * [progress] in `0f..1f`: `0f` = resting flat page, `1f` = gently glided past the left spine.
 */
@Composable
fun RealBookTurningSheetOverlay(
    progress: Float,
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
    sheetContent: @Composable BoxScope.() -> Unit = {}
) {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0.004f || clamped >= 0.996f) return

    val density = LocalDensity.current.density

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Wide, feather-soft cast shadow trailing smoothly behind the gliding sheet
        Canvas(modifier = Modifier.fillMaxSize()) {
            val shadowIntensity = sin(clamped * PI).toFloat()
            val liftedEdgeX = (size.width * (1f - clamped * 0.86f))
                .coerceIn(0f, size.width)
            val shadowSpan = (size.width * 0.36f).coerceAtLeast(48.dp.toPx())
            val maxShadowAlpha = if (palette.isDark) 0.24f else 0.13f

            val shadowStart = (liftedEdgeX - shadowSpan * 0.14f).coerceAtLeast(0f)
            val shadowEnd = (liftedEdgeX + shadowSpan).coerceAtMost(size.width)
            if (shadowEnd > shadowStart + 1f && shadowIntensity > 0.008f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = maxShadowAlpha * shadowIntensity),
                            0.28f to Color.Black.copy(alpha = maxShadowAlpha * 0.45f * shadowIntensity),
                            0.62f to Color.Black.copy(alpha = maxShadowAlpha * 0.14f * shadowIntensity),
                            1.0f to Color.Transparent
                        ),
                        startX = shadowStart,
                        endX = shadowEnd
                    ),
                    topLeft = Offset(shadowStart, 0f),
                    size = Size(shadowEnd - shadowStart, size.height)
                )
            }
        }

        // 2. Softly gliding & gently curling physical sheet displaying the real turning page
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val liftCurve = sin(clamped * PI).toFloat()
                    translationX = -size.width * clamped * 0.82f
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 32f * density
                    rotationY = -clamped * 20f
                    scaleY = 1f - (liftCurve * 0.006f)
                    alpha = ((1f - clamped) / 0.24f).coerceIn(0f, 1f)
                }
                .drawWithContent {
                    drawContent()
                    val curve = sin(clamped * PI).toFloat()
                    if (curve > 0.008f) {
                        val sheenAlpha = if (palette.isDark) 0.035f else 0.09f
                        val rimAlpha = if (palette.isDark) 0.16f else 0.075f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.035f * curve),
                                    0.48f to Color.Transparent,
                                    0.84f to Color.White.copy(alpha = sheenAlpha * curve),
                                    0.96f to Color.Black.copy(alpha = rimAlpha * 0.55f * curve),
                                    1.0f to Color.Black.copy(alpha = rimAlpha * curve)
                                )
                            )
                        )
                    }
                    val edgePx = 1.dp.toPx()
                    drawRect(
                        color = palette.edge.copy(alpha = (curve * 0.65f).coerceIn(0f, 0.55f)),
                        topLeft = Offset(size.width - edgePx, 0f),
                        size = Size(edgePx, size.height)
                    )
                }
        ) {
            RealBookPaperSurface(palette = palette) {
                sheetContent()
            }
        }
    }
}
