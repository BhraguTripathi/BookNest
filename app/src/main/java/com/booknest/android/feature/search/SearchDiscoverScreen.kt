package com.booknest.android.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.booknest.android.core.ui.components.BookCoverCard
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.theme.CanvasLight
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralDarkText
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.InkMuted
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.model.SearchSort
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchDiscoverScreen(
    onBookClick: (String) -> Unit,
    presetMode: SearchFilterMode? = null,
    presetSubject: String? = null,
    presetAuthor: String? = null,
    presetNonce: Int = 0,
    contentBottomPadding: Dp = 16.dp,
    viewModel: SearchDiscoverViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(presetNonce) {
        if (presetNonce > 0) {
            viewModel.applyExternalPreset(
                mode = presetMode,
                subject = presetSubject,
                author = presetAuthor
            )
        }
    }

    val availableModes = remember(state.sources) {
        SearchFilterMode.entries.filter { mode ->
            when (mode) {
                SearchFilterMode.TEXTBOOKS -> state.sources.openstax
                SearchFilterMode.BORROW -> state.sources.lending
                SearchFilterMode.AUDIOBOOKS -> state.sources.librivox
                else -> true
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 14.dp,
            bottom = contentBottomPadding + 28.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Search & Discover",
                    style = MaterialTheme.typography.headlineLarge,
                    color = InkPrimary
                )
                Surface(
                    shape = CircleShape,
                    color = SurfaceWhite,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { showFilterSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Advanced filters",
                            tint = InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Live Pill Search Bar
        item(span = { GridItemSpan(2) }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                color = SurfaceWhite,
                shadowElevation = 0.5.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = state.query,
                        onValueChange = viewModel::onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                        cursorBrush = SolidColor(CoralAccent),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (state.query.isEmpty()) {
                                    Text(
                                        text = "Search millions of free books...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = InkMuted
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.onQueryChange("") },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = InkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Active Author filter chip if tapped from Top Authors
        if (state.authorFilter.isNotBlank()) {
            item(span = { GridItemSpan(2) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = viewModel::clearAuthorFilter)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Author: ${state.authorFilter}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SurfaceWhite
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove author filter",
                                tint = CoralAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Horizontal Filter Mode Chips (All, Clean Text, Textbooks, Audiobooks, Borrow Free)
        item(span = { GridItemSpan(2) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableModes, key = { it.key }) { mode ->
                    val selected = state.selectedMode == mode
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) CharcoalDark else InputFill,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { viewModel.selectMode(mode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) SurfaceWhite else InkPrimary
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(CoralAccent)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Explore Genres tag cloud (coral + charcoal chips matching mockup)
        item(span = { GridItemSpan(2) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Explore Genres",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.genres.forEach { genre ->
                        val selected = state.selectedGenre?.key == genre.key
                        val bg = when {
                            selected -> CharcoalDark
                            genre.isHighlighted -> CoralAccent
                            else -> InputFill
                        }
                        val fg = when {
                            selected || genre.isHighlighted -> SurfaceWhite
                            else -> InkPrimary
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = bg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.toggleGenre(genre) }
                        ) {
                            Text(
                                text = genre.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Results count + tappable language/era indicator
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val formatted = NumberFormat.getNumberInstance(Locale.US).format(state.totalCount)
                Text(
                    text = if (state.isLoading) "Searching free libraries..." else "$formatted free books",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceWhite,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showFilterSheet = true }
                ) {
                    val eraPrefix = if (state.selectedEra != SearchEra.ANY) "${state.selectedEra.label} · " else ""
                    Text(
                        text = "$eraPrefix${state.selectedLanguage.label}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = CoralAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Error banner if offline
        state.errorMessage?.let { err ->
            item(span = { GridItemSpan(2) }) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CoralSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralDarkText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Loading indicator or 2-column Book Grid
        if (state.isLoading) {
            item(span = { GridItemSpan(2) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                }
            }
        } else if (state.books.isEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No books matched", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            "Try fewer words, switch to 'All', or clear the genre filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        } else {
            itemsIndexed(state.books, key = { _, b -> b.id }) { idx, book ->
                if (idx >= state.books.lastIndex - 4) {
                    LaunchedEffect(idx) { viewModel.loadMore() }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onBookClick(book.id) }
                ) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        BookCoverCard(
                            book = book,
                            onClick = { onBookClick(book.id) },
                            width = 160.dp,
                            badgeLabel = book.sourceBadgeLabel(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (state.isLoadingMore) {
                item(span = { GridItemSpan(2) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = CoralAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        AdvancedFilterBottomSheet(
            era = state.selectedEra,
            sort = state.selectedSort,
            language = state.selectedLanguage,
            onDismiss = { showFilterSheet = false },
            onApply = { era, sort, lang ->
                viewModel.updateAdvancedFilters(era, sort, lang)
                showFilterSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AdvancedFilterBottomSheet(
    era: SearchEra,
    sort: SearchSort,
    language: BookLanguage,
    onDismiss: () -> Unit,
    onApply: (SearchEra, SearchSort, BookLanguage) -> Unit
) {
    var chosenEra by remember { mutableStateOf(era) }
    var chosenSort by remember { mutableStateOf(sort) }
    var chosenLanguage by remember { mutableStateOf(language) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Filter & Sort", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Written", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchEra.entries.forEach { item ->
                        val active = chosenEra == item
                        FilterOptionPill(item.label, active) { chosenEra = item }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Order", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchSort.entries.forEach { item ->
                        val active = chosenSort == item
                        FilterOptionPill(item.label, active) { chosenSort = item }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Book Language", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BookLanguage.entries.forEach { item ->
                        val active = chosenLanguage == item
                        FilterOptionPill(item.label, active) { chosenLanguage = item }
                    }
                }
            }

            BookNestSolidButton(
                text = "Apply Filters",
                onClick = { onApply(chosenEra, chosenSort, chosenLanguage) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun FilterOptionPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) CharcoalDark else InputFill,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) SurfaceWhite else InkPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
