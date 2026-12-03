package com.booknest.android.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.core.ui.components.BookCoverCard
import com.booknest.android.core.ui.components.BookTypographicCover
import com.booknest.android.core.ui.components.SegmentedPillBar
import com.booknest.android.core.ui.theme.CanvasLight
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.LibraryBookItem
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.repository.ActiveLoan

@Composable
fun MyLibraryScreen(
    onBookClick: (String) -> Unit,
    onResumeBook: (bookId: String, mode: ReaderMode) -> Unit,
    contentBottomPadding: Dp = 16.dp,
    viewModel: MyLibraryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var bookPendingRemoval by remember { mutableStateOf<LibraryBookItem?>(null) }

    LaunchedEffect(state.lastRemovedEntry) {
        if (state.lastRemovedEntry != null) {
            val result = snackbarHostState.showSnackbar(
                message = "Removed from your library",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoRemove()
            } else {
                viewModel.clearUndo()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight)
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 14.dp,
                bottom = contentBottomPadding + 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Library",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary
                    )
                    if (state.readingBooks.isNotEmpty() || state.savedBooks.isNotEmpty() || state.finishedBooks.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (state.tidyMode) CharcoalDark else InputFill,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(onClick = viewModel::toggleTidyMode)
                        ) {
                            Text(
                                text = if (state.tidyMode) "Done" else "Remove books",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.tidyMode) SurfaceWhite else InkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Segmented pill switcher: Reading | Saved | Finished
            item(span = { GridItemSpan(3) }) {
                SegmentedPillBar(
                    options = listOf("Reading", "Saved", "Finished"),
                    selectedIndex = state.selectedTab,
                    onSelect = viewModel::selectTab
                )
            }

            // Dark charcoal "Continue Reading" hero card with direct Remove button
            val continueItem = state.continueReading
            if (continueItem != null && state.selectedTab == 0) {
                item(span = { GridItemSpan(3) }) {
                    ContinueReadingHeroCard(
                        item = continueItem,
                        activeLoan = state.activeLoans[continueItem.book.id],
                        onResume = { onResumeBook(continueItem.book.id, continueItem.mode) },
                        onClick = { onBookClick(continueItem.book.id) },
                        onRemoveClick = { bookPendingRemoval = continueItem }
                    )
                }
            }

            // Active library grid or empty state
            val activeBooks = state.activeList
            if (activeBooks.isNotEmpty()) {
                items(activeBooks, key = { it.book.id }) { item ->
                    val loan = state.activeLoans[item.book.id]
                    BookCoverCard(
                        book = item.book,
                        onClick = { onBookClick(item.book.id) },
                        onLongClick = { bookPendingRemoval = item },
                        width = 110.dp,
                        progressPct = item.progressPct.takeIf { it > 0f },
                        showBookmarkRibbon = !state.tidyMode && item.onShelf,
                        showRemoveButton = state.tidyMode,
                        onRemoveClick = { viewModel.removeBook(item.book.id) },
                        badgeLabel = loan?.remainingLabel()
                    )
                }
            } else {
                item(span = { GridItemSpan(3) }) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceWhite,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val title = when (state.selectedTab) {
                                0 -> "Nothing in progress yet"
                                1 -> "Your shelf is ready"
                                else -> "No finished books yet"
                            }
                            val sub = when (state.selectedTab) {
                                0 -> "Open any classic below to start reading with real page turns, highlights, and dictionary lookup."
                                1 -> "Tap the bookmark icon on any book to save it to your shelf."
                                else -> "Books you finish reading will be celebrated right here."
                            }
                            Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                    }
                }
            }

            // Suggested classics shelf at bottom so Library is always rich and inviting
            if (state.suggestedClassics.isNotEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    Text(
                        text = "Free Classics to Start",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(state.suggestedClassics, key = { "sug_${it.id}" }) { book ->
                    BookCoverCard(
                        book = book,
                        onClick = { onBookClick(book.id) },
                        width = 110.dp
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentBottomPadding + 8.dp)
        )
    }

    val pending = bookPendingRemoval
    if (pending != null) {
        val hasLoan = state.activeLoans[pending.book.id] != null
        AlertDialog(
            onDismissRequest = { bookPendingRemoval = null },
            containerColor = SurfaceWhite,
            title = { Text("Remove Book?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = if (hasLoan) {
                        "Remove \"${pending.book.title}\" from your library and return your active borrowed loan?"
                    } else {
                        "Remove \"${pending.book.title}\" from your reading list?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        bookPendingRemoval = null
                        viewModel.removeBook(pending.book.id)
                    }
                ) {
                    Text("Remove", color = CoralAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookPendingRemoval = null }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun ContinueReadingHeroCard(
    item: LibraryBookItem,
    activeLoan: ActiveLoan?,
    onResume: () -> Unit,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val pctInt = (item.progressPct * 100).toInt().coerceIn(1, 100)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CharcoalDark,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .aspectRatio(0.67f)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    val url = item.book.bestCoverUrl("M")
                    if (url != null) {
                        SubcomposeAsyncImage(
                            model = url,
                            contentDescription = item.book.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = { BookTypographicCover(item.book) },
                            error = { BookTypographicCover(item.book) }
                        )
                    } else {
                        BookTypographicCover(item.book)
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Continue Reading",
                        style = MaterialTheme.typography.titleMedium,
                        color = SurfaceWhite,
                        modifier = Modifier.padding(end = 34.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.book.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = SurfaceWhite.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeLoan != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Borrowed · ${activeLoan.remainingLabel()} (auto-returns)",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoralAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(SurfaceWhite.copy(alpha = 0.2f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.progressPct.coerceIn(0.05f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(CoralAccent)
                            )
                        }
                        Text(
                            text = "$pctInt%",
                            style = MaterialTheme.typography.labelSmall,
                            color = SurfaceWhite.copy(alpha = 0.85f)
                        )
                    }
                    item.chapterTitle?.takeIf { it.isNotBlank() }?.let { ch ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ch,
                            style = MaterialTheme.typography.labelSmall,
                            color = SurfaceWhite.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onResume)
                    ) {
                        Text(
                            text = "Resume",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = CharcoalDark,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Direct Remove icon button on Continue Reading card
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SurfaceWhite.copy(alpha = 0.14f))
                    .clickable(onClick = onRemoveClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove from reading",
                    tint = SurfaceWhite.copy(alpha = 0.88f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}
