package com.booknest.android.feature.detail

import android.widget.Toast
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.booknest.android.core.ui.components.BorrowDurationDialog
import com.booknest.android.core.ui.components.InternetArchiveConnectDialog
import com.booknest.android.core.ui.components.PrimaryArrowButton
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.repository.BorrowDuration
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
    val book = state.book
    val context = LocalContext.current
    var showIaConnectDialog by remember { mutableStateOf(false) }
    var showBorrowDialog by remember { mutableStateOf(false) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }
    var pendingBorrowDuration by remember { mutableStateOf<BorrowDuration?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshIaSession()
    }

    LaunchedEffect(state.statusNotice) {
        state.statusNotice?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeStatusNotice()
        }
    }

    fun triggerBorrowFlow() {
        if (book == null) return
        if (state.activeLoan != null) {
            onOpenReader(book.id, ReaderMode.LENDING)
        } else {
            showBorrowDialog = true
        }
    }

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
                            state.isBorrowActionRunning -> "Borrowing…"
                            state.activeLoan != null -> "Continue Borrowed Book · ${state.activeLoan!!.remainingLabel()}"
                            state.progressPct > 0.01f -> "Continue Reading · ${(state.progressPct * 100).toInt()}%"
                            book.kind == BookKind.TEXTBOOK -> "Read Textbook"
                            book.access == BookAccess.BORROWABLE && book.gutId.isNullOrBlank() -> "Borrow & Read (1 Day)"
                            else -> "Start Reading"
                        }
                        PrimaryArrowButton(
                            text = ctaLabel,
                            enabled = !state.isBorrowActionRunning,
                            onClick = {
                                val isBorrowOnly = book.access == BookAccess.BORROWABLE && book.gutId.isNullOrBlank()
                                if (isBorrowOnly && state.activeLoan == null) {
                                    triggerBorrowFlow()
                                } else {
                                    val targetMode = when {
                                        book.kind == BookKind.TEXTBOOK -> ReaderMode.PDF
                                        isBorrowOnly -> ReaderMode.LENDING
                                        state.progressPct > 0.01f && state.savedMode != null -> state.savedMode!!
                                        state.sources.gutenberg -> ReaderMode.TEXT
                                        state.sources.archive && !book.scanId.isNullOrBlank() -> ReaderMode.SCAN
                                        else -> ReaderMode.TEXT
                                    }
                                    onOpenReader(book.id, targetMode)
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
                // Dark charcoal rounded hero header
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.isInLibrary || state.activeLoan != null) {
                                IconButton(onClick = { showRemoveConfirmDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove from reading list",
                                        tint = SurfaceWhite.copy(alpha = 0.88f)
                                    )
                                }
                            }
                            IconButton(onClick = viewModel::toggleShelf) {
                                Icon(
                                    imageVector = if (state.onShelf) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = if (state.onShelf) "Remove from shelf" else "Save to shelf",
                                    tint = if (state.onShelf) CoralAccent else SurfaceWhite
                                )
                            }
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

                // "Ways to Read" coral & charcoal tactile action cards — 100% in-app
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (book.kind == BookKind.TEXTBOOK) {
                        WayToReadCard(
                            title = "Read\nTextbook",
                            subtitle = "In-App PDF Reader",
                            icon = Icons.Rounded.PictureAsPdf,
                            background = CoralAccent,
                            onClick = { onOpenReader(book.id, ReaderMode.PDF) },
                            modifier = Modifier.weight(1f)
                        )
                    } else if (book.access == BookAccess.BORROWABLE) {
                        if (state.sources.gutenberg && !book.gutId.isNullOrBlank()) {
                            WayToReadCard(
                                title = "Read\nClean Text",
                                subtitle = "Gutenberg",
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                background = CoralAccent,
                                onClick = { onOpenReader(book.id, ReaderMode.TEXT) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        WayToReadCard(
                            title = if (state.activeLoan != null) "Read\nBorrowed" else "Borrow &\nRead",
                            subtitle = state.activeLoan?.remainingLabel() ?: "Default 1 Day",
                            icon = Icons.Rounded.AutoStories,
                            background = CoralAccent,
                            onClick = ::triggerBorrowFlow,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        if (state.sources.gutenberg) {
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
                        if (state.sources.librivox) {
                            WayToReadCard(
                                title = "Listen\nAudiobook",
                                subtitle = book.audioRuntime ?: "LibriVox",
                                icon = Icons.Rounded.Headphones,
                                background = CoralAccent,
                                onClick = { onListenAudiobook(book) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Internet Archive Lending Account & Active Loan status strip
                if (book.access == BookAccess.BORROWABLE) {
                    Spacer(Modifier.height(12.dp))
                    val loan = state.activeLoan
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (loan != null || state.iaSession.isConnected) Color(0xFFE6F4EA) else CoralSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (loan != null || state.iaSession.isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = if (loan != null || state.iaSession.isConnected) Color(0xFF1E7E34) else CoralAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = when {
                                    loan != null -> "Borrowed for ${loan.durationLabel} · ${loan.remainingLabel()} (auto-returns)"
                                    state.iaSession.isConnected -> "Internet Archive connected (${state.iaSession.accountLabel ?: "Member"}) — tap Borrow to choose duration"
                                    else -> "Connect your free Internet Archive account to borrow & read in-app"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (loan != null) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CharcoalDark,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = viewModel::returnActiveLoan)
                                ) {
                                    Text(
                                        text = "Return",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SurfaceWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else if (!state.iaSession.isConnected) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CoralAccent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showIaConnectDialog = true }
                                ) {
                                    Text(
                                        text = "Connect",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SurfaceWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Offline Download strip for public-domain books, OpenStax textbooks & LibriVox audio
                if (state.canDownloadOffline) {
                    Spacer(Modifier.height(14.dp))
                    val offline = state.offlineInfo
                    val isSavedOffline = offline?.isAvailableOffline == true
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSavedOffline) Color(0xFFE6F4EA) else InputFill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSavedOffline) Icons.Rounded.DownloadDone else Icons.Rounded.FileDownload,
                                    contentDescription = null,
                                    tint = if (isSavedOffline) Color(0xFF1E7E34) else CoralAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val sizeMb = ((offline?.totalBytes ?: 0L) / (1024f * 1024f))
                                    Text(
                                        text = when {
                                            state.isDownloadingOffline -> state.offlineStatusLabel ?: "Downloading for offline use…"
                                            isSavedOffline -> {
                                                val kinds = buildList {
                                                    if (offline?.hasText == true) add("Book")
                                                    if (offline?.hasPdf == true) add("PDF")
                                                    if (offline?.hasAudio == true) add("Audio")
                                                }.joinToString(" + ")
                                                val sizeTxt = if (sizeMb >= 0.1f) String.format(" · %.1f MB", sizeMb) else ""
                                                "Saved Offline ($kinds$sizeTxt)"
                                            }
                                            book.kind == BookKind.TEXTBOOK -> "Download textbook PDF for offline study"
                                            else -> "Save public-domain edition for offline reading"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = InkPrimary
                                    )
                                }
                                if (isSavedOffline && !state.isDownloadingOffline) {
                                    TextButton(onClick = viewModel::removeOfflineDownload) {
                                        Text("Remove", color = CoralAccent, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            if (state.isDownloadingOffline) {
                                LinearProgressIndicator(
                                    progress = { state.offlineProgress.coerceIn(0f, 1f) },
                                    color = CoralAccent,
                                    trackColor = SurfaceWhite,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val bookSaved = offline?.hasText == true || offline?.hasPdf == true
                                    if (!bookSaved) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = CharcoalDark,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.downloadForOffline(includeAudio = false) }
                                        ) {
                                            Text(
                                                text = if (book.kind == BookKind.TEXTBOOK) "Download PDF" else "Save Book Offline",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = SurfaceWhite,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                    if (book.kind != BookKind.TEXTBOOK && state.sources.librivox && offline?.hasAudio != true) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = CoralAccent,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.downloadForOffline(includeAudio = true) }
                                        ) {
                                            Text(
                                                text = "Save Audio Offline",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = SurfaceWhite,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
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
                            ?: "Free to read from public library archives. Open directly inside BookNest's distraction-free reader with themes, highlights, bookmarks, and instant dictionary lookup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }

                // Reading Activity summary if user started this book
                if (state.isInLibrary || state.progressPct > 0f || state.highlightsCount > 0 || state.bookmarksCount > 0) {
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = InputFill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ActivityMiniStat("${(state.progressPct * 100).toInt()}%", "Progress")
                                ActivityMiniStat(formatReadingTime(state.totalReadSeconds), "Time read")
                                ActivityMiniStat("${state.highlightsCount}", "Highlights")
                                ActivityMiniStat("${state.bookmarksCount}", "Bookmarks")
                            }
                            if (state.isInLibrary || state.activeLoan != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showRemoveConfirmDialog = true }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = CoralAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (state.activeLoan != null) {
                                            "Remove from Reading & Return Book"
                                        } else {
                                            "Remove from Reading List"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = CoralAccent
                                    )
                                }
                            }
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

    if (showBorrowDialog && book != null) {
        BorrowDurationDialog(
            bookTitle = book.title,
            isIaConnected = state.iaSession.isConnected,
            initialDuration = BorrowDuration.ONE_DAY,
            onDismiss = { showBorrowDialog = false },
            onConfirmBorrow = { duration ->
                showBorrowDialog = false
                if (state.iaSession.isConnected) {
                    viewModel.borrowAndProceed(duration) {
                        onOpenReader(book.id, ReaderMode.LENDING)
                    }
                } else {
                    pendingBorrowDuration = duration
                    showIaConnectDialog = true
                }
            },
            onPreviewOnly = {
                showBorrowDialog = false
                onOpenReader(book.id, ReaderMode.LENDING)
            }
        )
    }

    if (showIaConnectDialog) {
        InternetArchiveConnectDialog(
            onDismiss = {
                showIaConnectDialog = false
                pendingBorrowDuration = null
                viewModel.refreshIaSession()
            },
            onConnected = { session ->
                showIaConnectDialog = false
                viewModel.refreshIaSession()
                val chosen = pendingBorrowDuration
                pendingBorrowDuration = null
                if (chosen != null && book != null) {
                    viewModel.borrowAndProceed(chosen) {
                        onOpenReader(book.id, ReaderMode.LENDING)
                    }
                } else {
                    Toast.makeText(
                        context,
                        "Connected as ${session.accountLabel ?: "Internet Archive Member"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onSignInWithEmail = viewModel::signInIa
        )
    }

    if (showRemoveConfirmDialog && book != null) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("Remove from Reading?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = if (state.activeLoan != null) {
                        "Remove \"${book.title}\" from your reading list and return your active Internet Archive loan?"
                    } else {
                        "Remove \"${book.title}\" from your reading list and My Library?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirmDialog = false
                        viewModel.removeFromReadingAndLibrary()
                    }
                ) {
                    Text("Remove", color = CoralAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirmDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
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
