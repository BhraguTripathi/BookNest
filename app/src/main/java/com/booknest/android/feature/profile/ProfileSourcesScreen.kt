package com.booknest.android.feature.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.booknest.android.core.ui.components.BookNestSolidButton
import com.booknest.android.core.ui.components.InternetArchiveConnectDialog
import com.booknest.android.core.ui.theme.BorderSubtle
import com.booknest.android.core.ui.theme.CanvasLight
import com.booknest.android.core.ui.theme.CharcoalDark
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.CoralSoft
import com.booknest.android.core.ui.theme.DividerLight
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.InputFill
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.BookSourceType
import com.booknest.android.data.repository.InternetArchiveSessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSourcesScreen(
    onOpenSubject: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onOpenBook: (String) -> Unit,
    onSignedOut: () -> Unit,
    contentBottomPadding: Dp = 16.dp,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showIaConnectDialog by remember { mutableStateOf(false) }
    var showIaLoansDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshIaSession()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val payload = viewModel.generateExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    Toast.makeText(context, "Reading data exported!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Export failed.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 14.dp,
            bottom = contentBottomPadding + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Title
        item {
            Text(
                text = "Profile & Sources",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary
            )
        }

        // User row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(CharcoalDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.profile.name.take(1).uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = SurfaceWhite
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Hello, ${state.profile.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = state.profile.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
                Row {
                    IconButton(onClick = { showEditNameDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit name", tint = InkPrimary)
                    }
                    IconButton(onClick = { viewModel.signOut(onSignedOut) }) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = InkSecondary)
                    }
                }
            }
        }

        // Dark charcoal 2x2 Reading Stats Card (white numbers + coral labels matching mockup)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CharcoalDark,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatCell(
                            value = formatReadingTime(state.stats.secondsThisWeek),
                            label = "Time this week",
                            modifier = Modifier.weight(1f)
                        )
                        StatCell(
                            value = state.stats.currentStreakDays.toString(),
                            label = if (state.stats.currentStreakDays == 1) "Day streak" else "Days streak",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatCell(
                            value = state.stats.booksFinished.toString(),
                            label = "Finished",
                            modifier = Modifier.weight(1f)
                        )
                        StatCell(
                            value = state.stats.totalHighlights.toString(),
                            label = "Highlights",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Internet Archive Lending Account card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Lending Account",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceWhite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (state.iaSession.isConnected) Color(0xFFE6F4EA) else CoralSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.iaSession.isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.AccountBalance,
                                    contentDescription = null,
                                    tint = if (state.iaSession.isConnected) Color(0xFF1E7E34) else CoralAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Internet Archive",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = if (state.iaSession.isConnected) {
                                        "Connected as ${state.iaSession.accountLabel ?: "Member"}"
                                    } else {
                                        "Connect your free account to borrow & read lending books inside BookNest."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (state.iaSession.isConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = InputFill,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showIaLoansDialog = true }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "My Loans",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = InkPrimary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CoralSoft,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            viewModel.disconnectIaAccount()
                                            Toast.makeText(
                                                context,
                                                "Disconnected Internet Archive account",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 11.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LinkOff,
                                            contentDescription = null,
                                            tint = CoralAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Disconnect",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CoralAccent
                                        )
                                    }
                                }
                            }
                        } else {
                            BookNestSolidButton(
                                text = "Connect Internet Archive",
                                onClick = { showIaConnectDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Reading Language preference (defaults to English across all books & search)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Reading Language",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceWhite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Books open in ${state.preferredLanguage.label} by default. You can also switch anytime inside the reader.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BookLanguage.entries.forEach { lang ->
                                val selected = state.preferredLanguage == lang
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) CharcoalDark else InputFill,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { viewModel.setPreferredLanguage(lang) }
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
                }
            }
        }

        // Free Book Sources toggles (all 6 SpineBrew libraries)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Free Book Sources",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = "BookNest doesn't host books — it connects directly to these free public libraries. Switch any source off to hide it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceWhite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        BookSourceType.entries.forEachIndexed { index, source ->
                            val checked = state.sources.isEnabled(source)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(source.accentHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = source.letter,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SurfaceWhite
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = source.tags.joinToString(" · ") +
                                            if (source.alwaysOn) " · Always on" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                }
                                Switch(
                                    checked = checked,
                                    enabled = !source.alwaysOn,
                                    onCheckedChange = { viewModel.toggleSource(source, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SurfaceWhite,
                                        checkedTrackColor = CoralAccent,
                                        uncheckedThumbColor = SurfaceWhite,
                                        uncheckedTrackColor = BorderSubtle,
                                        disabledCheckedThumbColor = SurfaceWhite,
                                        disabledCheckedTrackColor = CoralAccent.copy(alpha = 0.5f)
                                    )
                                )
                            }
                            if (index < BookSourceType.entries.lastIndex) {
                                HorizontalDivider(
                                    color = DividerLight,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Your Taste (top subjects & authors from reading activity)
        if (state.topSubjects.isNotEmpty() || state.topAuthors.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your Taste",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.topSubjects.forEach { sub ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = CoralSoft,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenSubject(sub.name) }
                            ) {
                                Text(
                                    text = sub.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CoralAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        state.topAuthors.forEach { au ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = InputFill,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenAuthor(au.name) }
                            ) {
                                Text(
                                    text = au.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Export Reading Data Row
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { exportLauncher.launch("booknest-reading-data.json") }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = null,
                        tint = CoralAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Export Reading Data",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "Save library, highlights, bookmarks & history as JSON",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = InkSecondary
                    )
                }
            }
        }

        // Recent Reading History
        if (state.history.isNotEmpty()) {
            item {
                Text(
                    text = "Reading History",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
            }
            items(state.history.take(10), key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenBook(item.bookId) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.bookTitle, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            Text(item.summary, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = InkSecondary
                        )
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        var draft by remember { mutableStateOf(state.profile.name) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("Update your name", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("Display name") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateName(draft)
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = CoralAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }

    if (showIaConnectDialog) {
        InternetArchiveConnectDialog(
            onDismiss = {
                showIaConnectDialog = false
                viewModel.refreshIaSession()
            },
            onConnected = { session ->
                showIaConnectDialog = false
                viewModel.refreshIaSession()
                Toast.makeText(
                    context,
                    "Connected as ${session.accountLabel ?: "Internet Archive Member"}",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onSignInWithEmail = viewModel::signInIa
        )
    }

    if (showIaLoansDialog) {
        InternetArchiveConnectDialog(
            onDismiss = {
                showIaLoansDialog = false
                viewModel.refreshIaSession()
            },
            onConnected = { viewModel.refreshIaSession() },
            initialUrl = InternetArchiveSessionManager.ARCHIVE_LOANS_URL,
            title = "My Borrowed Books",
            subtitle = "Manage your active Internet Archive loans",
            autoCloseOnLogin = false
        )
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            ),
            color = SurfaceWhite
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = CoralAccent
        )
    }
}

internal fun formatReadingTime(seconds: Long): String {
    if (seconds < 60L) return if (seconds > 0L) "1 min" else "0 min"
    val mins = seconds / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return if (hours > 0L) "${hours}h ${remMins}m" else "${mins} min"
}
