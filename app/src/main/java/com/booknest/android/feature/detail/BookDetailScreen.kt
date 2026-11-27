package com.booknest.android.feature.detail

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.booknest.android.core.ui.components.BookCoverCard
import com.booknest.android.core.ui.components.BookTypographicCover
import com.booknest.android.core.ui.components.PrimaryArrowButton
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.feature.profile.formatReadingTime

@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onOpenReader: (bookId: String, mode: ReaderMode) -> Unit,
    onListenAudiobook: (Book) -> Unit,
    onRelatedBookClick: (String) -> Unit,
    viewModel: BookDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun openExternalUrl(url: String) {
        runCatching {
            CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
        }
    }

    val book = state.book

    Scaffold(
        containerColor = SurfaceWhite,
        bottomBar = {
            if (book != null) {
                Surface(
                    color = SurfaceWhite,
                    shadowElevation = 8.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        val ctaLabel = when {
                            book.kind == BookKind.TEXTBOOK -> "Open Textbook"
                            book.access == BookAccess.BORROWABLE && book.gutId.isNullOrBlank() -> "Borrow Free"
                            state.progressPct > 0.01f -> "Continue Reading · ${(state.progressPct * 100).toInt()}%"
                            else -> "Start Reading"
                        }
                        PrimaryArrowButton(
                            text = ctaLabel,
                            onClick = {
                                when {
                                    book.kind == BookKind.TEXTBOOK && !book.webUrl.isNullOrBlank() ->
                                        openExternalUrl(book.webUrl)
                                    book.access == BookAccess.BORROWABLE && book.gutId.isNullOrBlank() ->
                                        state.borrowUrl?.let(::openExternalUrl)
                                    state.sources.gutenberg ->
                                        onOpenReader(book.id, ReaderMode.TEXT)
                                    state.sources.archive && !book.scanId.isNullOrBlank() ->
                                        onOpenReader(book.id, ReaderMode.SCAN)
                                    else ->
                                        onOpenReader(book.id, ReaderMode.TEXT)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CoralAccent)
            }
        } else if (book == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Book not found", style = MaterialTheme.typography.titleMedium, color = InkSecondary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .verticalScroll(rememberScrollState())
            ) {
                // Dark charcoal rounded hero header matching our Book Detail mockup
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(CharcoalDark)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = SurfaceWhite
                            )
                        }
                        IconButton(onClick = viewModel::toggleShelf) {
                            Icon(
                                imageVector = if (state.onShelf) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (state.onShelf) "Remove from shelf" else "Save to shelf",
                                tint = if (state.onShelf) CoralAccent else SurfaceWhite
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .width(142.dp)
                            .aspectRatio(0.67f)
                            .shadow(16.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        val coverUrl = book.bestCoverUrl("L")
                        if (coverUrl != null) {
                            SubcomposeAsyncImage(
                                model = coverUrl,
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

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = SurfaceWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SurfaceWhite.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                }

                // Pill metadata badges (Year · Pages · Source)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetaStatPill(
                        label = book.year ?: "Classic",
                        modifier = Modifier.weight(1f)
                    )
                    MetaStatPill(
                        label = book.pages?.let { "$it pages" } ?: if (book.kind == BookKind.TEXTBOOK) "Textbook" else "Free",
                        modifier = Modifier.weight(1f)
                    )
                    MetaStatPill(
                        label = book.genre ?: book.sourceBadgeLabel(),
                        modifier = Modifier.weight(1f)
                    )
                }

                // "Ways to Read" coral & charcoal tactile action cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (book.kind == BookKind.TEXTBOOK) {
                        book.webUrl?.let { url ->
                            WayToReadCard(
                                title = "Read\nOnline",
                                subtitle = "OpenStax Web",
                                icon = Icons.Rounded.OpenInBrowser,
                                background = CoralAccent,
                                onClick = { openExternalUrl(url) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        book.pdfUrl?.let { pdf ->
                            WayToReadCard(
                                title = "Download\nPDF",
                                subtitle = "Full textbook",
                                icon = Icons.Rounded.PictureAsPdf,
                                background = CharcoalDark,
                                onClick = { openExternalUrl(pdf) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        if (state.sources.gutenberg && book.access == BookAccess.PUBLIC) {
                            WayToReadCard(
                                title = "Read\nClean Text",
                                subtitle = "Gutenberg",
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                background = CoralAccent,
                                onClick = { onOpenReader(book.id, ReaderMode.TEXT) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.sources.archive && !book.scanId.isNullOrBlank()) {
                            WayToReadCard(
                                title = "Original\nPages",
                                subtitle = "IIIF Scan",
                                icon = Icons.Rounded.AutoStories,
                                background = CharcoalDark,
                                onClick = { onOpenReader(book.id, ReaderMode.SCAN) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.sources.librivox && book.access == BookAccess.PUBLIC) {
                            WayToReadCard(
                                title = "Listen\nAudiobook",
                                subtitle = book.audioRuntime ?: "LibriVox",
                                icon = Icons.Rounded.Headphones,
                                background = CoralAccent,
                                onClick = { onListenAudiobook(book) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.sources.lending && book.access == BookAccess.BORROWABLE) {
                            state.borrowUrl?.let { url ->
                                WayToReadCard(
                                    title = "Borrow\nFree",
                                    subtitle = "Archive.org",
                                    icon = Icons.Rounded.OpenInBrowser,
                                    background = CharcoalDark,
                                    onClick = { openExternalUrl(url) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Optional EPUB download pill
                state.epubUrl?.let { epub ->
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = InputFill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { openExternalUrl(epub) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = InkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Download Free EPUB (Project Gutenberg)",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                        }
                    }
                }

                // Synopsis
                Spacer(Modifier.height(20.dp))
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = "About this book",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.description
                            ?: "Free to read from public library archives. Open in BookNest's distraction-free reader with themes, highlights, and instant dictionary lookup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }

                // Reading Activity summary if user started this book
                if (state.progressPct > 0f || state.highlightsCount > 0 || state.bookmarksCount > 0) {
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = InputFill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ActivityMiniStat("${(state.progressPct * 100).toInt()}%", "Progress")
                            ActivityMiniStat(formatReadingTime(state.totalReadSeconds), "Time read")
                            ActivityMiniStat("${state.highlightsCount}", "Highlights")
                            ActivityMiniStat("${state.bookmarksCount}", "Bookmarks")
                        }
                    }
                }

                // Related Books carousel
                if (state.relatedBooks.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = "More like this",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(state.relatedBooks, key = { it.id }) { related ->
                            BookCoverCard(
                                book = related,
                                onClick = { onRelatedBookClick(related.id) },
                                width = 106.dp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MetaStatPill(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(12.dp),
        color = InputFill
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WayToReadCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(114.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SurfaceWhite,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        lineHeight = 16.sp
                    ),
                    color = SurfaceWhite,
                    maxLines = 2
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = SurfaceWhite.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ActivityMiniStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    }
}
