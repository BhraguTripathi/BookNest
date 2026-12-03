package com.booknest.android.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.SegmentedPillBar
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralDarkText
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.HighlightColor
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.Literata
import com.booknest.android.core.ui.theme.PlusJakartaSans
import com.booknest.android.core.ui.theme.ReaderTone
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.BookEditionOption
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.ReaderFontFace
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.ReaderPreferences
import com.booknest.android.data.model.ReadingBookmark

@Composable
internal fun FloatingDictionaryCard(
    popup: DictionaryPopupState,
    onDismiss: () -> Unit,
    onHighlightPassage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceWhite,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = popup.entry?.word ?: popup.word,
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    if (!popup.entry?.phonetic.isNullOrBlank()) {
                        Text(
                            text = popup.entry?.phonetic.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close dictionary", tint = InkSecondary, modifier = Modifier.size(18.dp))
                }
            }

            if (popup.isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = CoralAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text("Looking up definition...", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
            } else if (popup.entry == null) {
                Text(
                    text = "No dictionary entry found for \"${popup.word}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            } else {
                popup.entry.meanings.take(2).forEach { meaning ->
                    Text(
                        text = meaning.partOfSpeech,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CoralAccent
                    )
                    meaning.definitions.take(2).forEach { def ->
                        Text(
                            text = "• $def",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary
                        )
                    }
                }
                Text(
                    text = "Source: ${popup.entry.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }

            HorizontalDivider(color = InputFill)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalDark,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onHighlightPassage)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Highlight, contentDescription = null, tint = CoralAccent, modifier = Modifier.size(16.dp))
                        Text("Highlight passage", style = MaterialTheme.typography.labelMedium, color = SurfaceWhite)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HighlightEditorSheet(
    paragraph: BookParagraph,
    onDismiss: () -> Unit,
    onSave: (colorKey: String, note: String) -> Unit
) {
    var selectedColor by remember { mutableStateOf(HighlightColor.CORAL) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Highlight Passage", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = selectedColor.lightFill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = paragraph.text.take(180) + if (paragraph.text.length > 180) "…" else "",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = Literata),
                    color = InkPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HighlightColor.entries.forEach { hc ->
                    val chosen = hc == selectedColor
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(hc.swatch)
                            .border(if (chosen) 3.dp else 0.dp, if (chosen) CharcoalDark else Color.Transparent, CircleShape)
                            .clickable { selectedColor = hc }
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Add a note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            BookNestSolidButton(
                text = "Save Highlight",
                onClick = { onSave(selectedColor.key, note) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceBottomSheet(
    prefs: ReaderPreferences,
    isScanMode: Boolean,
    canSwitchEdition: Boolean,
    onToneChange: (ReaderTone) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onFontFaceChange: (ReaderFontFace) -> Unit,
    onScrollModeChange: (Boolean) -> Unit,
    onVolumeKeyPagingChange: (Boolean) -> Unit,
    onLanguageChange: (BookLanguage) -> Unit,
    onOpenEditionPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Reading Appearance", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)

            // Theme Swatches: White, Paper, Night
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderTone.entries.forEach { tone ->
                    val pal = tone.palette()
                    val selected = prefs.tone == tone
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = pal.page,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) CoralAccent else InputFill,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToneChange(tone) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tone.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = pal.ink
                            )
                        }
                    }
                }
            }

            // Book Edition Language selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Book language", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                    Text(prefs.language.label, style = MaterialTheme.typography.labelMedium, color = CoralAccent)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BookLanguage.entries, key = { it.code }) { lang ->
                        val selected = prefs.language == lang
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) CharcoalDark else InputFill,
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onLanguageChange(lang) }
                        ) {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) SurfaceWhite else InkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (!isScanMode) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Text size", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                        Text("${prefs.fontSizeSp} pt", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                    Slider(
                        value = prefs.fontSizeSp.toFloat(),
                        onValueChange = { onFontSizeChange(it.toInt()) },
                        valueRange = 14f..26f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = CoralAccent,
                            activeTrackColor = CoralAccent,
                            inactiveTrackColor = InputFill
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReaderFontFace.entries.forEach { face ->
                        val selected = prefs.fontFace == face
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) CharcoalDark else InputFill,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onFontFaceChange(face) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = face.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = if (face == ReaderFontFace.SERIF) Literata else PlusJakartaSans
                                    ),
                                    color = if (selected) SurfaceWhite else InkPrimary
                                )
                            }
                        }
                    }
                }

                SegmentedPillBar(
                    options = listOf("Page Flip", "Continuous Scroll"),
                    selectedIndex = if (prefs.scrollMode) 1 else 0,
                    onSelect = { onScrollModeChange(it == 1) }
                )
            }

            // Hardware Volume-Key Page Turning toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = InputFill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Volume-key page turning",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = "Use Volume Down / Up to flip pages softly",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }
                    Switch(
                        checked = prefs.volumeKeyPaging,
                        onCheckedChange = onVolumeKeyPagingChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SurfaceWhite,
                            checkedTrackColor = CoralAccent
                        )
                    )
                }
            }

            if (canSwitchEdition) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CharcoalDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onOpenEditionPicker()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                            contentDescription = null,
                            tint = CoralAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Switch Book Edition / Scan",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = SurfaceWhite
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditionPickerSheet(
    editions: List<BookEditionOption>,
    isLoading: Boolean,
    onSelectEdition: (BookEditionOption) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Choose Edition or Scan",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
            Text(
                text = "Pick another digitized print edition if the current scan has missing pages, poor print quality, or limited preview.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = CoralAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                        Text("Inspecting available editions…", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                }
            } else if (editions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No alternative scanned editions were found for this language.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(editions, key = { it.itemId }) { edition ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (edition.isCurrent) CharcoalDark else InputFill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectEdition(edition) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = edition.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (edition.isCurrent) SurfaceWhite else InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = buildString {
                                            edition.year?.let { append(it).append(" · ") }
                                            append(edition.itemId)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (edition.isCurrent) SurfaceWhite.copy(alpha = 0.72f) else InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (edition.isBorrowable) Color(0xFFE6F4EA) else CoralSoft
                                ) {
                                    Text(
                                        text = if (edition.isBorrowable) "${edition.languageBadge} · Full" else "${edition.languageBadge} · Preview",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (edition.isBorrowable) Color(0xFF1E7E34) else CoralDarkText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                if (edition.isCurrent) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Current edition",
                                        tint = CoralAccent,
                                        modifier = Modifier.size(18.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderContentsSheet(
    state: ReaderUiState,
    onSelectChapter: (Int) -> Unit,
    onSelectScanPage: (Int) -> Unit,
    onSelectPdfPage: (Int) -> Unit,
    onSelectLendingPage: (Int) -> Unit,
    onDeleteHighlight: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SegmentedPillBar(
                options = listOf("Chapters", "Highlights", "Bookmarks"),
                selectedIndex = tab,
                onSelect = { tab = it }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (tab) {
                    0 -> {
                        val chapters = state.parsedText?.chapters.orEmpty()
                        if (chapters.isEmpty()) {
                            item {
                                Text(
                                    text = when (state.mode) {
                                        ReaderMode.PDF -> "Use the scrubber below to jump between textbook pages."
                                        ReaderMode.LENDING -> "Use the scrubber below to jump between book pages."
                                        else -> "Use the scrubber below to jump between scanned pages."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else {
                            items(chapters, key = { it.index }) { ch ->
                                val active = ch.index == state.currentChapterIndex
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) CharcoalDark else InputFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectChapter(ch.index) }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                        Text(
                                            text = ch.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (active) SurfaceWhite else InkPrimary
                                        )
                                        ch.subtitle?.let { sub ->
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (active) SurfaceWhite.copy(alpha = 0.72f) else InkSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (state.highlights.isEmpty()) {
                            item {
                                Text(
                                    "Long-press any paragraph while reading to highlight it and add notes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else {
                            items(state.highlights, key = { it.id }) { hl ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = HighlightColor.fromKey(hl.colorKey).lightFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectChapter(hl.chapterIndex) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = hl.selectedText,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = Literata),
                                                color = InkPrimary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (hl.note.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = hl.note,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = InkSecondary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteHighlight(hl.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete highlight", tint = InkSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (state.bookmarks.isEmpty()) {
                            item {
                                Text(
                                    "Tap the bookmark icon at the top right to save your place.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else {
                            items(state.bookmarks, key = { it.id }) { bm: ReadingBookmark ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = InputFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            when (bm.mode) {
                                                ReaderMode.TEXT -> onSelectChapter(bm.chapterIndex)
                                                ReaderMode.SCAN -> onSelectScanPage(bm.scanPage)
                                                ReaderMode.PDF -> onSelectPdfPage(bm.scanPage)
                                                ReaderMode.LENDING -> onSelectLendingPage(bm.scanPage)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bm.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark", tint = InkSecondary, modifier = Modifier.size(18.dp))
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
}
