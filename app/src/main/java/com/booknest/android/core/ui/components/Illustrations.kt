package com.booknest.android.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.SurfaceWhite

/**
 * Editorial illustration 1: Hands emerging from a laptop holding an open coral book.
 */
@Composable
fun OnboardingLaptopBookArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.012f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Laptop screen outer frame
        val screenW = w * 0.62f
        val screenH = h * 0.42f
        val screenLeft = (w - screenW) / 2f
        val screenTop = h * 0.34f
        drawRoundRect(
            color = SurfaceWhite,
            topLeft = Offset(screenLeft, screenTop),
            size = Size(screenW, screenH),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        // Inner dark screen
        val pad = w * 0.03f
        drawRoundRect(
            color = CharcoalDark,
            topLeft = Offset(screenLeft + pad, screenTop + pad),
            size = Size(screenW - pad * 2, screenH - pad * 1.8f),
            cornerRadius = CornerRadius(w * 0.015f, w * 0.015f)
        )
        // Laptop base
        drawRoundRect(
            color = SurfaceWhite,
            topLeft = Offset(w * 0.12f, screenTop + screenH + h * 0.015f),
            size = Size(w * 0.76f, h * 0.032f),
            cornerRadius = CornerRadius(h * 0.016f, h * 0.016f)
        )

        // Open coral book rising above the laptop
        val bookMidX = w * 0.50f
        val bookTopY = h * 0.23f
        val bookBotY = h * 0.56f
        val leftBook = Path().apply {
            moveTo(bookMidX, bookTopY + h * 0.05f)
            quadraticTo(w * 0.37f, bookTopY - h * 0.03f, w * 0.27f, bookTopY + h * 0.01f)
            lineTo(w * 0.27f, bookBotY - h * 0.03f)
            quadraticTo(w * 0.38f, bookBotY - h * 0.04f, bookMidX, bookBotY + h * 0.02f)
            close()
        }
        val rightBook = Path().apply {
            moveTo(bookMidX, bookTopY + h * 0.05f)
            quadraticTo(w * 0.63f, bookTopY - h * 0.03f, w * 0.73f, bookTopY + h * 0.01f)
            lineTo(w * 0.73f, bookBotY - h * 0.03f)
            quadraticTo(w * 0.62f, bookBotY - h * 0.04f, bookMidX, bookBotY + h * 0.02f)
            close()
        }
        drawPath(leftBook, color = CoralAccent)
        drawPath(rightBook, color = CoralAccent)
        drawPath(leftBook, color = SurfaceWhite, style = stroke)
        drawPath(rightBook, color = SurfaceWhite, style = stroke)

        // Spine crease & title label lines on right cover
        drawLine(
            color = SurfaceWhite,
            start = Offset(bookMidX, bookTopY + h * 0.05f),
            end = Offset(bookMidX, bookBotY + h * 0.02f),
            strokeWidth = w * 0.012f,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = SurfaceWhite,
            topLeft = Offset(w * 0.57f, h * 0.36f),
            size = Size(w * 0.10f, h * 0.045f),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = w * 0.008f)
        )
        drawLine(
            color = SurfaceWhite,
            start = Offset(w * 0.59f, h * 0.382f),
            end = Offset(w * 0.65f, h * 0.382f),
            strokeWidth = w * 0.008f,
            cap = StrokeCap.Round
        )

        // Stylized left & right hands holding the book edges
        val leftHand = Path().apply {
            moveTo(w * 0.25f, screenTop + screenH - pad)
            lineTo(w * 0.25f, h * 0.55f)
            quadraticTo(w * 0.22f, h * 0.45f, w * 0.28f, h * 0.41f)
            lineTo(w * 0.35f, h * 0.49f)
            quadraticTo(w * 0.37f, h * 0.55f, w * 0.33f, h * 0.61f)
            lineTo(w * 0.33f, screenTop + screenH - pad)
            close()
        }
        val rightHand = Path().apply {
            moveTo(w * 0.75f, screenTop + screenH - pad)
            lineTo(w * 0.75f, h * 0.55f)
            quadraticTo(w * 0.78f, h * 0.45f, w * 0.72f, h * 0.41f)
            lineTo(w * 0.65f, h * 0.49f)
            quadraticTo(w * 0.63f, h * 0.55f, w * 0.67f, h * 0.61f)
            lineTo(w * 0.67f, screenTop + screenH - pad)
            close()
        }
        drawPath(leftHand, color = SurfaceWhite)
        drawPath(rightHand, color = SurfaceWhite)
        drawPath(leftHand, color = CharcoalDark, style = stroke)
        drawPath(rightHand, color = CharcoalDark, style = stroke)

        // Finger detail lines
        for (i in 0..2) {
            val fy = h * (0.47f + i * 0.032f)
            drawLine(CharcoalDark, Offset(w * 0.27f, fy), Offset(w * 0.33f, fy + h * 0.012f), w * 0.008f, StrokeCap.Round)
            drawLine(CharcoalDark, Offset(w * 0.73f, fy), Offset(w * 0.67f, fy + h * 0.012f), w * 0.008f, StrokeCap.Round)
        }
    }
}

/**
 * Editorial illustration 2: Reader leaning against a tall stack of white & coral books.
 */
@Composable
fun OnboardingBookStackArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val darkStroke = Stroke(width = w * 0.011f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Stack of 6 alternating books on the left
        data class StackBook(val x: Float, val y: Float, val bw: Float, val bh: Float, val coral: Boolean)
        val books = listOf(
            StackBook(0.11f, 0.22f, 0.52f, 0.095f, true),
            StackBook(0.16f, 0.315f, 0.48f, 0.085f, false),
            StackBook(0.14f, 0.40f, 0.44f, 0.08f, true),
            StackBook(0.13f, 0.48f, 0.47f, 0.085f, false),
            StackBook(0.15f, 0.565f, 0.45f, 0.085f, false),
            StackBook(0.11f, 0.65f, 0.50f, 0.11f, true)
        )
        books.forEach { b ->
            val left = w * b.x
            val top = h * b.y
            val bw = w * b.bw
            val bh = h * b.bh
            // Book cover body
            drawRoundRect(
                color = if (b.coral) CoralAccent else SurfaceWhite,
                topLeft = Offset(left, top),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bh * 0.42f, bh * 0.42f)
            )
            // White page block cutout on left side of coral books
            if (b.coral) {
                drawRoundRect(
                    color = SurfaceWhite,
                    topLeft = Offset(left, top + bh * 0.12f),
                    size = Size(bw * 0.36f, bh * 0.76f),
                    cornerRadius = CornerRadius(bh * 0.25f, bh * 0.25f)
                )
            }
            drawRoundRect(
                color = CharcoalDark,
                topLeft = Offset(left, top),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bh * 0.42f, bh * 0.42f),
                style = darkStroke
            )
            // Page lines
            drawLine(
                color = CharcoalDark,
                start = Offset(left + bw * 0.08f, top + bh * 0.42f),
                end = Offset(left + bw * 0.28f, top + bh * 0.42f),
                strokeWidth = w * 0.007f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = CharcoalDark,
                start = Offset(left + bw * 0.08f, top + bh * 0.62f),
                end = Offset(left + bw * 0.24f, top + bh * 0.62f),
                strokeWidth = w * 0.007f,
                cap = StrokeCap.Round
            )
        }

        // Stylized seated reader leaning peacefully against the stack
        // Flowing black hair halo
        val hair = Path().apply {
            moveTo(w * 0.65f, h * 0.30f)
            cubicTo(w * 0.49f, h * 0.30f, w * 0.46f, h * 0.48f, w * 0.54f, h * 0.57f)
            lineTo(w * 0.72f, h * 0.46f)
            cubicTo(w * 0.77f, h * 0.36f, w * 0.73f, h * 0.30f, w * 0.65f, h * 0.30f)
            close()
        }
        drawPath(hair, color = Color(0xFF0E0E10))

        // Torso & legs (crisp editorial white silhouette with dark strokes)
        val body = Path().apply {
            moveTo(w * 0.64f, h * 0.43f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.60f, h * 0.76f)
            lineTo(w * 0.85f, h * 0.76f)
            lineTo(w * 0.79f, h * 0.54f)
            lineTo(w * 0.68f, h * 0.54f)
            close()
        }
        drawPath(body, color = SurfaceWhite)
        drawPath(body, color = CharcoalDark, style = darkStroke)

        // Head
        drawCircle(
            color = SurfaceWhite,
            radius = w * 0.055f,
            center = Offset(w * 0.69f, h * 0.37f)
        )
        drawCircle(
            color = CharcoalDark,
            radius = w * 0.055f,
            center = Offset(w * 0.69f, h * 0.37f),
            style = darkStroke
        )
        // Friendly smile dot & arc
        drawCircle(CharcoalDark, radius = w * 0.007f, center = Offset(w * 0.705f, h * 0.36f))

        // Sneakers at bottom right
        drawRoundRect(
            color = SurfaceWhite,
            topLeft = Offset(w * 0.55f, h * 0.69f),
            size = Size(w * 0.14f, h * 0.07f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawRoundRect(
            color = CharcoalDark,
            topLeft = Offset(w * 0.55f, h * 0.69f),
            size = Size(w * 0.14f, h * 0.07f),
            cornerRadius = CornerRadius(12f, 12f),
            style = darkStroke
        )
        drawRoundRect(
            color = SurfaceWhite,
            topLeft = Offset(w * 0.73f, h * 0.69f),
            size = Size(w * 0.14f, h * 0.07f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawRoundRect(
            color = CharcoalDark,
            topLeft = Offset(w * 0.73f, h * 0.69f),
            size = Size(w * 0.14f, h * 0.07f),
            cornerRadius = CornerRadius(12f, 12f),
            style = darkStroke
        )
    }
}

/**
 * Editorial illustration 3: Curious reader with glasses, coral globe, magnifier & open book.
 */
@Composable
fun OnboardingExploreArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val darkStroke = Stroke(width = w * 0.011f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Tilted white browser card in background
        val card = Path().apply {
            moveTo(w * 0.16f, h * 0.37f)
            lineTo(w * 0.74f, h * 0.25f)
            lineTo(w * 0.84f, h * 0.60f)
            lineTo(w * 0.26f, h * 0.73f)
            close()
        }
        drawPath(card, color = SurfaceWhite)
        drawPath(card, color = CharcoalDark, style = darkStroke)

        // Browser window 3 dots
        for (i in 0..2) {
            drawCircle(
                color = CharcoalDark,
                radius = w * 0.010f,
                center = Offset(w * (0.21f + i * 0.032f), h * (0.39f - i * 0.008f)),
                style = Stroke(width = w * 0.007f)
            )
        }

        // Reader silhouette in center
        val torso = Path().apply {
            moveTo(w * 0.38f, h * 0.70f)
            lineTo(w * 0.42f, h * 0.47f)
            lineTo(w * 0.57f, h * 0.47f)
            lineTo(w * 0.61f, h * 0.70f)
            close()
        }
        drawPath(torso, color = SurfaceWhite)
        drawPath(torso, color = CharcoalDark, style = darkStroke)

        // Reader head + dark hair
        drawCircle(
            color = Color(0xFF101012),
            radius = w * 0.075f,
            center = Offset(w * 0.46f, h * 0.34f)
        )
        drawCircle(
            color = SurfaceWhite,
            radius = w * 0.068f,
            center = Offset(w * 0.49f, h * 0.37f)
        )
        drawCircle(
            color = CharcoalDark,
            radius = w * 0.068f,
            center = Offset(w * 0.49f, h * 0.37f),
            style = darkStroke
        )
        // Coral eyeglasses
        drawCircle(CoralAccent, radius = w * 0.022f, center = Offset(w * 0.475f, h * 0.365f), style = Stroke(w * 0.008f))
        drawCircle(CoralAccent, radius = w * 0.022f, center = Offset(w * 0.525f, h * 0.365f), style = Stroke(w * 0.008f))

        // Floating coral globe speech bubble at top right
        val globeCenter = Offset(w * 0.68f, h * 0.29f)
        val globeR = w * 0.095f
        drawCircle(CoralAccent, radius = globeR, center = globeCenter)
        drawCircle(SurfaceWhite, radius = globeR * 0.56f, center = globeCenter, style = Stroke(w * 0.008f))
        drawLine(
            SurfaceWhite,
            Offset(globeCenter.x - globeR * 0.56f, globeCenter.y),
            Offset(globeCenter.x + globeR * 0.56f, globeCenter.y),
            w * 0.007f
        )
        drawLine(
            SurfaceWhite,
            Offset(globeCenter.x, globeCenter.y - globeR * 0.56f),
            Offset(globeCenter.x, globeCenter.y + globeR * 0.56f),
            w * 0.007f
        )

        // Coral magnifying glass on the right
        val magCenter = Offset(w * 0.77f, h * 0.46f)
        drawCircle(CoralAccent, radius = w * 0.055f, center = magCenter, style = Stroke(w * 0.013f))
        drawLine(
            CoralAccent,
            start = Offset(magCenter.x + w * 0.04f, magCenter.y + w * 0.04f),
            end = Offset(magCenter.x + w * 0.11f, magCenter.y + w * 0.10f),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round
        )

        // Small coral accent card bottom left
        drawRoundRect(
            color = SurfaceWhite,
            topLeft = Offset(w * 0.24f, h * 0.56f),
            size = Size(w * 0.16f, h * 0.15f),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawRoundRect(
            color = CharcoalDark,
            topLeft = Offset(w * 0.24f, h * 0.56f),
            size = Size(w * 0.16f, h * 0.15f),
            cornerRadius = CornerRadius(14f, 14f),
            style = darkStroke
        )
        drawCircle(CoralAccent, radius = w * 0.025f, center = Offset(w * 0.31f, h * 0.625f))

        // Open book foreground bottom right
        val openBook = Path().apply {
            moveTo(w * 0.52f, h * 0.72f)
            lineTo(w * 0.74f, h * 0.63f)
            lineTo(w * 0.85f, h * 0.69f)
            lineTo(w * 0.63f, h * 0.77f)
            close()
        }
        drawPath(openBook, color = SurfaceWhite)
        drawPath(openBook, color = CharcoalDark, style = darkStroke)
    }
}

/**
 * Home dark promo banner editorial art: reader peeking behind an open coral book.
 */
@Composable
fun PromoReaderBannerArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Dark flowing hair silhouette behind head
        drawCircle(
            color = Color(0xFF0E0E10),
            radius = h * 0.34f,
            center = Offset(w * 0.60f, h * 0.45f)
        )
        // Subtle dotted sparkle stars
        val stars = listOf(
            Offset(w * 0.25f, h * 0.22f),
            Offset(w * 0.86f, h * 0.24f),
            Offset(w * 0.18f, h * 0.42f),
            Offset(w * 0.89f, h * 0.52f)
        )
        stars.forEach { pt ->
            drawCircle(SurfaceWhite.copy(alpha = 0.5f), radius = w * 0.015f, center = pt)
        }

        // Reader face
        drawCircle(
            color = SurfaceWhite,
            radius = h * 0.16f,
            center = Offset(w * 0.57f, h * 0.37f)
        )
        drawCircle(
            color = CharcoalDark,
            radius = h * 0.16f,
            center = Offset(w * 0.57f, h * 0.37f),
            style = stroke
        )
        // Little smile
        drawCircle(CharcoalDark, radius = w * 0.018f, center = Offset(w * 0.54f, h * 0.36f))
        drawCircle(CharcoalDark, radius = w * 0.018f, center = Offset(w * 0.60f, h * 0.36f))

        // Open coral book held in front
        val book = Path().apply {
            moveTo(w * 0.22f, h * 0.54f)
            lineTo(w * 0.66f, h * 0.54f)
            lineTo(w * 0.74f, h * 0.96f)
            lineTo(w * 0.28f, h * 0.96f)
            close()
        }
        drawPath(book, color = CoralAccent)
        drawPath(book, color = SurfaceWhite, style = stroke)

        // White page flutter on left
        val pageLeft = Path().apply {
            moveTo(w * 0.22f, h * 0.54f)
            lineTo(w * 0.10f, h * 0.46f)
            lineTo(w * 0.20f, h * 0.88f)
            lineTo(w * 0.28f, h * 0.96f)
            close()
        }
        drawPath(pageLeft, color = SurfaceWhite)
        drawPath(pageLeft, color = CharcoalDark, style = stroke)

        // Decorative white squiggle lines on book cover
        drawLine(
            SurfaceWhite,
            Offset(w * 0.40f, h * 0.72f),
            Offset(w * 0.55f, h * 0.72f),
            w * 0.02f,
            StrokeCap.Round
        )
        drawLine(
            SurfaceWhite.copy(alpha = 0.7f),
            Offset(w * 0.43f, h * 0.80f),
            Offset(w * 0.53f, h * 0.80f),
            w * 0.016f,
            StrokeCap.Round
        )
    }
}
