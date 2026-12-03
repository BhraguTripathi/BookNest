package com.booknest.android.feature.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CharcoalElevated
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.SurfaceWhite

/**
 * Reusable vector-drawn BookNest / SpineBrew twin-spine emblem (upright warm-paper spine +
 * leaning coral spine) used on both the Splash Screen and Auth Welcome header.
 */
@Composable
fun BookNestBrandEmblem(
    size: Dp = 88.dp,
    leanAngleDeg: Float = -14f,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = CharcoalElevated,
        shadowElevation = 10.dp
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Subtle coral ambient glow behind spines
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CoralAccent.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.56f, h * 0.52f),
                    radius = w * 0.48f
                ),
                center = Offset(w * 0.56f, h * 0.52f),
                radius = w * 0.48f
            )

            // Left upright warm-ivory book spine
            val leftX = w * 0.25f
            val leftY = h * 0.20f
            val spineW = w * 0.20f
            val leftH = h * 0.60f
            val radius = CornerRadius(w * 0.05f, w * 0.05f)
            drawRoundRect(
                color = Color(0xFFFAF5E8),
                topLeft = Offset(leftX, leftY),
                size = Size(spineW, leftH),
                cornerRadius = radius
            )
            // Book spine bands
            drawRect(
                color = CharcoalDark.copy(alpha = 0.38f),
                topLeft = Offset(leftX, leftY + leftH * 0.18f),
                size = Size(spineW, h * 0.035f)
            )
            drawRect(
                color = CharcoalDark.copy(alpha = 0.38f),
                topLeft = Offset(leftX, leftY + leftH * 0.76f),
                size = Size(spineW, h * 0.035f)
            )

            // Right leaning coral book spine
            val rightX = w * 0.53f
            val rightY = h * 0.26f
            val rightH = h * 0.54f
            rotate(
                degrees = leanAngleDeg,
                pivot = Offset(rightX + spineW * 0.5f, rightY + rightH)
            ) {
                drawRoundRect(
                    color = CoralAccent,
                    topLeft = Offset(rightX, rightY),
                    size = Size(spineW, rightH),
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = SurfaceWhite.copy(alpha = 0.82f),
                    topLeft = Offset(rightX + spineW * 0.16f, rightY + rightH * 0.22f),
                    size = Size(spineW * 0.68f, h * 0.035f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

@Composable
fun BookNestSplashScreen() {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        revealed = true
    }

    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.88f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splashAlpha"
    )
    val leanAngle by animateFloatAsState(
        targetValue = if (revealed) -14f else -3f,
        animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
        label = "spineLean"
    )

    val pulse = rememberInfiniteTransition(label = "splashPulse")
    val barFraction by pulse.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "barFraction"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF161618),
                        CharcoalDark,
                        Color(0xFF211D1B)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = contentAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BookNestBrandEmblem(
                size = 96.dp,
                leanAngleDeg = leanAngle
            )

            Spacer(Modifier.height(22.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Book",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = Literata,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = Color(0xFFFAF5E8)
                )
                Text(
                    text = "Nest",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = Literata,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = CoralAccent
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Classics · Textbooks · Lending · Audiobooks",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 0.9.sp
                ),
                color = SurfaceWhite.copy(alpha = 0.62f)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(SurfaceWhite.copy(alpha = 0.14f)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp * barFraction)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(CoralAccent)
                )
            }
            Text(
                text = "SPINEBREW EDITION",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 2.0.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = SurfaceWhite.copy(alpha = 0.42f)
            )
        }
    }
}
