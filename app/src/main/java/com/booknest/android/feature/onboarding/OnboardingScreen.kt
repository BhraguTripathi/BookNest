package com.booknest.android.feature.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.booknest.android.core.ui.components.BookNestOutlinedButton
import com.booknest.android.core.ui.components.OnboardingBookStackArt
import com.booknest.android.core.ui.components.OnboardingExploreArt
import com.booknest.android.core.ui.components.OnboardingLaptopBookArt
import com.booknest.android.core.ui.components.PrimaryArrowButton
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.SurfaceWhite
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val title: String,
    val description: String
)

private val onboardingSlides = listOf(
    OnboardingSlide(
        title = "Fuel Your Imagination,\nOne Page at a Time",
        description = "Discover millions of free classics, textbooks, and audiobooks — read or listen anytime, anywhere."
    ),
    OnboardingSlide(
        title = "Endless Books, Endless\nAdventures",
        description = "Turn every moment into an adventure with clean proofread editions, original printed scans, and LibriVox audio."
    ),
    OnboardingSlide(
        title = "Where Every Page\nComes to Life",
        description = "Dive into captivating tales with highlights, instant dictionary lookup, and a calm distraction-free reader."
    )
)

@Composable
fun OnboardingScreen(
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { onboardingSlides.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceWhite)
    ) {
        // Dark rounded top illustration area matching BookNest screenshot 1
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.55f)
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(CharcoalDark)
                .statusBarsPadding()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 36.dp)
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (page) {
                        0 -> OnboardingLaptopBookArt()
                        1 -> OnboardingBookStackArt()
                        else -> OnboardingExploreArt()
                    }
                }
            }

            // Custom pill pager dots at bottom center of dark card
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(onboardingSlides.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (isSelected) 26.dp else 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) SurfaceWhite else SurfaceWhite.copy(alpha = 0.28f)
                            )
                            .animateContentSize()
                    )
                }
            }
        }

        // Crisp white lower panel with bold typography & action row
        val slide = onboardingSlides[pagerState.currentPage]
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = slide.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = slide.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkSecondary
                )
            }

            val isLastPage = pagerState.currentPage == onboardingSlides.lastIndex
            if (isLastPage) {
                PrimaryArrowButton(
                    text = "Next",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookNestOutlinedButton(
                        text = "Skip",
                        onClick = onSkip,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryArrowButton(
                        text = "Next",
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        modifier = Modifier.weight(1.05f)
                    )
                }
            }
        }
    }
}
