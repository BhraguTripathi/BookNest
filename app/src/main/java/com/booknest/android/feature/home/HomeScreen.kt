package com.booknest.android.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.booknest.android.core.ui.components.AuthorAvatarItem
import com.booknest.android.core.ui.components.BookCoverCard
import com.booknest.android.core.ui.components.PromoReaderBannerArt
import com.booknest.android.core.ui.components.SectionHeaderRow
import com.booknest.android.core.ui.theme.CanvasLight
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.InkMuted
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.SearchFilterMode

@Composable
fun HomeScreen(
    onBookClick: (String) -> Unit,
    onSearchBarClick: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onExploreFilterClick: (mode: SearchFilterMode, subject: String) -> Unit,
    onOpenReader: (String, ReaderMode) -> Unit,
    contentBottomPadding: androidx.compose.ui.unit.Dp = 16.dp,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showRemoveActiveDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight),
        contentPadding = PaddingValues(top = 12.dp, bottom = contentBottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // 1. Greeting Header matching BookNest screenshot 3
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CharcoalDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.userName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = SurfaceWhite
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Hello, ${state.userName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = state.greeting,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }

                // Circular white notification bell with coral unread dot
                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable { showNotificationsDialog = true },
                    shape = CircleShape,
                    color = SurfaceWhite,
                    shadowElevation = 1.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                            tint = InkPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .offset(x = 6.dp, y = (-6).dp)
                                .clip(CircleShape)
                                .background(CoralAccent)
                        )
                    }
                }
            }
        }

        // 2. Pill Search Bar ("Search here...")
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onSearchBarClick),
                shape = RoundedCornerShape(24.dp),
                color = SurfaceWhite,
                shadowElevation = 0.5.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Search here...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkMuted
                    )
                }
            }
        }

        // 3. Dark Charcoal Featured Hero Banner ("Read Smarter, Dream Bigger" or Active Book)
        item {
            val active = state.activeReading
            val activeLoan = state.activeReadingLoan
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(148.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        if (active != null) onOpenReader(active.book.id, active.mode)
                        else onBookClick(state.bookOfTheDay.id)
                    },
                shape = RoundedCornerShape(20.dp),
                color = CharcoalDark
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1.25f),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (active != null) {
                                    "Continue Reading\n${active.book.title}"
                                } else {
                                    "Read Smarter, Dream\nBigger"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 18.sp,
                                    lineHeight = 23.sp
                                ),
                                color = SurfaceWhite,
                                maxLines = 2
                            )
                            if (activeLoan != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Borrowed · ${activeLoan.remainingLabel()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralAccent
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SurfaceWhite,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        if (active != null) onOpenReader(active.book.id, active.mode)
                                        else onBookClick(state.bookOfTheDay.id)
                                    }
                            ) {
                                Text(
                                    text = if (active != null) {
                                        "Resume · ${(active.progressPct * 100).toInt()}%"
                                    } else {
                                        "Get started"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = CharcoalDark,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            PromoReaderBannerArt(modifier = Modifier.fillMaxSize())
                        }
                    }

                    if (active != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(SurfaceWhite.copy(alpha = 0.14f))
                                .clickable { showRemoveActiveDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove currently reading book",
                                tint = SurfaceWhite.copy(alpha = 0.88f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. "Books for you" horizontal carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeaderRow(
                    title = "Books for you",
                    onActionClick = { onExploreFilterClick(SearchFilterMode.CLEAN, "") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.booksForYou, key = { it.id }) { book ->
                        BookCoverCard(
                            book = book,
                            onClick = { onBookClick(book.id) },
                            width = 114.dp,
                            progressPct = state.progressByBookId[book.id],
                            showBookmarkRibbon = book.id in state.savedBookIds
                        )
                    }
                }
            }
        }

        // 5. "Top Authors" circular portrait row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeaderRow(
                    title = "Top Authors",
                    onActionClick = { onExploreFilterClick(SearchFilterMode.ALL, "") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.topAuthors, key = { it.id }) { author ->
                        AuthorAvatarItem(
                            author = author,
                            onClick = { onAuthorClick(author.fullName) }
                        )
                    }
                }
            }
        }

        // 6. Free OpenStax Textbooks shelf (when OpenStax source is enabled)
        if (state.showTextbooks) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeaderRow(
                        title = "Free Textbooks",
                        onActionClick = { onExploreFilterClick(SearchFilterMode.TEXTBOOKS, "") },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(state.textbooks, key = { it.id }) { textbook ->
                            BookCoverCard(
                                book = textbook,
                                onClick = { onBookClick(textbook.id) },
                                width = 114.dp,
                                badgeLabel = textbook.genre ?: "OpenStax"
                            )
                        }
                    }
                }
            }
        }

        // 7. SpineBrew Genre Shelves (Mystery, Sci-Fi, Philosophy)
        items(state.extraShelves, key = { it.title }) { shelf ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeaderRow(
                    title = shelf.title,
                    onActionClick = { onExploreFilterClick(SearchFilterMode.CLEAN, shelf.subjectQuery) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(shelf.books, key = { "${shelf.title}_${it.id}" }) { book ->
                        BookCoverCard(
                            book = book,
                            onClick = { onBookClick(book.id) },
                            width = 114.dp,
                            progressPct = state.progressByBookId[book.id]
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("Today's Pick", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Today's featured free classic is \"${state.bookOfTheDay.title}\" by ${state.bookOfTheDay.author}. Open it as clean proofread text, original printed pages, or a free LibriVox audiobook.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationsDialog = false
                        onBookClick(state.bookOfTheDay.id)
                    }
                ) {
                    Text("View book", color = CoralAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationsDialog = false }) {
                    Text("Close", color = InkSecondary)
                }
            }
        )
    }

    val activeBook = state.activeReading
    if (showRemoveActiveDialog && activeBook != null) {
        AlertDialog(
            onDismissRequest = { showRemoveActiveDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("Remove from Reading?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = if (state.activeReadingLoan != null) {
                        "Remove \"${activeBook.book.title}\" from Continue Reading and return your active borrowed loan?"
                    } else {
                        "Remove \"${activeBook.book.title}\" from your currently reading list?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveActiveDialog = false
                        viewModel.removeActiveReading(activeBook.book.id)
                    }
                ) {
                    Text("Remove", color = CoralAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveActiveDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}
