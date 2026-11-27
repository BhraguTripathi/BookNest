package com.booknest.android.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.audio.AudioPlayerState
import com.booknest.android.core.ui.components.BookTypographicCover
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import kotlin.math.sin

@Composable
fun MiniAudioPlayerBar(
    state: AudioPlayerState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val book = state.book ?: return
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(16.dp),
        color = CharcoalDark,
        shadowElevation = 8.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    val url = book.bestCoverUrl("S")
                    if (url != null) {
                        SubcomposeAsyncImage(
                            model = url,
                            contentDescription = book.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = { BookTypographicCover(book) },
                            error = { BookTypographicCover(book) }
                        )
                    } else {
                        BookTypographicCover(book)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = SurfaceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.currentTrack?.title
                            ?: if (state.isBuffering) "Loading LibriVox audio..." else book.author,
                        style = MaterialTheme.typography.labelSmall,
                        color = SurfaceWhite.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.isBuffering) {
                    CircularProgressIndicator(
                        color = CoralAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = SurfaceWhite
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close player",
                        tint = SurfaceWhite.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(SurfaceWhite.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(CoralAccent)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullAudioPlayerSheet(
    state: AudioPlayerState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit
) {
    val book = state.book ?: return
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Dark charcoal rounded top deck with coral-framed cover & animated coral waveform
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(CharcoalDark)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize",
                            tint = SurfaceWhite
                        )
                    }
                    Text(
                        text = "LibriVox Audiobook",
                        style = MaterialTheme.typography.labelMedium,
                        color = SurfaceWhite.copy(alpha = 0.72f)
                    )
                    IconButton(onClick = { showSleepDialog = !showSleepDialog }) {
                        Icon(
                            imageVector = Icons.Rounded.NightsStay,
                            contentDescription = "Sleep timer",
                            tint = if (state.sleepTimerRemainingSec != null) CoralAccent else SurfaceWhite
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Coral-framed cover box matching mockup
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .aspectRatio(1.05f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(CoralAccent)
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(210.dp)
                            .aspectRatio(0.67f)
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        val url = book.bestCoverUrl("L")
                        if (url != null) {
                            SubcomposeAsyncImage(
                                model = url,
                                contentDescription = book.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                loading = { BookTypographicCover(book) },
                                error = { BookTypographicCover(book) }
                            )
                        } else {
                            BookTypographicCover(book)
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                CoralWaveformBar(
                    isPlaying = state.isPlaying,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(34.dp)
                )

                Spacer(Modifier.height(8.dp))
            }

            // Crisp white lower controls deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    text = state.currentTrack?.title ?: book.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${book.title} · ${book.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                state.error?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = CoralAccent)
                }

                if (showSleepDialog) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(null to "Off", 15 to "15m", 30 to "30m", 45 to "45m").forEach { (mins, lbl) ->
                            val selected = state.sleepTimerMinutes == mins
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) CharcoalDark else InputFill,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSetSleepTimer(mins)
                                        showSleepDialog = false
                                    }
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) SurfaceWhite else InkPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Coral scrubber
                val maxDur = state.durationMs.coerceAtLeast(1L)
                Slider(
                    value = state.positionMs.coerceIn(0L, maxDur).toFloat(),
                    onValueChange = { onSeekTo(it.toLong()) },
                    valueRange = 0f..maxDur.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = CoralAccent,
                        activeTrackColor = CoralAccent,
                        inactiveTrackColor = InputFill
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatAudioTimestamp(state.positionMs), style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    state.sleepTimerRemainingSec?.let { rem ->
                        Text(
                            text = "Sleep ${rem / 60}:${(rem % 60).toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoralAccent
                        )
                    }
                    Text(formatAudioTimestamp(state.durationMs), style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }

                Spacer(Modifier.height(12.dp))

                // Transport buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousTrack) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous chapter", tint = InkPrimary, modifier = Modifier.size(28.dp))
                    }
                    IconButton(onClick = { onSkipBy(-15_000L) }) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Back 15s", tint = InkPrimary, modifier = Modifier.size(28.dp))
                    }
                    Surface(
                        shape = CircleShape,
                        color = CharcoalDark,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isBuffering) {
                                CircularProgressIndicator(
                                    color = CoralAccent,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = SurfaceWhite,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = { onSkipBy(30_000L) }) {
                        Icon(Icons.Rounded.Forward30, contentDescription = "Forward 30s", tint = InkPrimary, modifier = Modifier.size(28.dp))
                    }
                    IconButton(onClick = onNextTrack) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next chapter", tint = InkPrimary, modifier = Modifier.size(28.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Speed pill + Chapter list button matching mockup
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = InputFill,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onCycleSpeed)
                    ) {
                        Text(
                            text = "${state.playbackSpeed}x",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = InputFill,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showChaptersSheet = !showChaptersSheet }
                    ) {
                        Text(
                            text = "Chapter list (${state.currentTrackIndex + 1}/${state.tracks.size.coerceAtLeast(1)})",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }

                // Inline expandable chapter list
                if (showChaptersSheet && state.tracks.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.tracks, key = { it.index }) { track ->
                            val current = track.index == state.currentTrackIndex
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (current) CoralSoft else InputFill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectTrack(track.index)
                                        showChaptersSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (current) {
                                            Icon(
                                                imageVector = Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                tint = CoralAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = if (current) CoralAccent else InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    track.durationSec?.let { sec ->
                                        Text(
                                            text = formatAudioTimestamp(sec * 1000L),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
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

@Composable
private fun CoralWaveformBar(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    Canvas(modifier = modifier) {
        val barCount = 29
        val spacing = size.width / barCount
        val barWidth = spacing * 0.48f
        val center = barCount / 2f
        for (i in 0 until barCount) {
            val dist = kotlin.math.abs(i - center) / center
            val envelope = (1f - dist * 0.72f).coerceAtLeast(0.18f)
            val animFactor = if (isPlaying) {
                0.55f + 0.45f * kotlin.math.abs(sin(phase + i * 0.55f))
            } else {
                0.45f + 0.25f * kotlin.math.abs(sin(i * 0.7f))
            }
            val barH = (size.height * envelope * animFactor).coerceAtLeast(4f)
            val x = i * spacing + (spacing - barWidth) / 2f
            val y = (size.height - barH) / 2f
            drawRoundRect(
                color = CoralAccent.copy(alpha = 0.55f + 0.45f * envelope),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

private fun formatAudioTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
