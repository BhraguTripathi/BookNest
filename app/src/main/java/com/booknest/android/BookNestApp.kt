package com.booknest.android

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.booknest.android.audio.AudiobookController
import com.booknest.android.core.ui.theme.CanvasLight
import com.booknest.android.core.ui.theme.CoralAccent
import com.booknest.android.core.ui.theme.DividerLight
import com.booknest.android.core.ui.theme.InkPrimary
import com.booknest.android.core.ui.theme.InkSecondary
import com.booknest.android.core.ui.theme.SurfaceWhite
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.ReaderMode
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.repository.AuthRepository
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.feature.auth.AuthScreen
import com.booknest.android.feature.detail.BookDetailScreen
import com.booknest.android.feature.home.HomeScreen
import com.booknest.android.feature.library.MyLibraryScreen
import com.booknest.android.feature.onboarding.OnboardingScreen
import com.booknest.android.feature.player.FullAudioPlayerSheet
import com.booknest.android.feature.player.MiniAudioPlayerBar
import com.booknest.android.feature.profile.ProfileSourcesScreen
import com.booknest.android.feature.reader.BookReaderScreen
import com.booknest.android.feature.search.SearchDiscoverScreen
import com.booknest.android.feature.splash.BookNestSplashScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AppStartDestination {
    data object Loading : AppStartDestination
    data object Onboarding : AppStartDestination
    data object Auth : AppStartDestination
    data object Main : AppStartDestination
}

@HiltViewModel
class AppRootViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val authRepository: AuthRepository,
    private val iaSessionManager: InternetArchiveSessionManager,
    val audiobookController: AudiobookController
) : ViewModel() {

    init {
        // Automatically return any borrowed books whose loan period has ended
        viewModelScope.launch {
            while (true) {
                runCatching { iaSessionManager.processExpiredLoans() }
                delay(60_000L)
            }
        }
    }

    val startDestination: StateFlow<AppStartDestination> = combine(
        prefs.onboardingCompleted,
        authRepository.activeProfile
    ) { onboardingDone, profile ->
        when {
            profile != null -> AppStartDestination.Main
            onboardingDone -> AppStartDestination.Auth
            else -> AppStartDestination.Onboarding
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppStartDestination.Loading
    )

    fun skipOnboardingAsGuest() {
        viewModelScope.launch {
            authRepository.continueAsGuest("Reader")
        }
    }

    fun finishOnboardingToAuth() {
        viewModelScope.launch {
            prefs.setOnboardingCompleted(true)
        }
    }
}

private enum class MainTab(
    val label: String,
    val iconOutline: ImageVector,
    val iconFilled: ImageVector
) {
    HOME("Home", Icons.Outlined.Home, Icons.Rounded.Home),
    LIBRARY("My Library", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Rounded.MenuBook),
    SEARCH("Search", Icons.Outlined.Search, Icons.Rounded.Search),
    PROFILE("Profile", Icons.Outlined.PersonOutline, Icons.Rounded.Person)
}

@Composable
fun BookNestApp(
    rootViewModel: AppRootViewModel = hiltViewModel()
) {
    val startDest by rootViewModel.startDestination.collectAsStateWithLifecycle()
    val audioState by rootViewModel.audiobookController.state.collectAsStateWithLifecycle()
    var splashMinElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(650L)
        splashMinElapsed = true
    }

    val showSplash = startDest == AppStartDestination.Loading || !splashMinElapsed

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 360),
        label = "rootSplashCrossfade"
    ) { isSplashVisible ->
        if (isSplashVisible) {
            BookNestSplashScreen()
        } else {
            val navController = rememberNavController()
            val initialRoute = remember {
                when (startDest) {
                    AppStartDestination.Onboarding -> "onboarding"
                    AppStartDestination.Auth -> "auth"
                    else -> "main"
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = initialRoute
                ) {
                    composable("onboarding") {
                        OnboardingScreen(
                            onSkip = {
                                rootViewModel.skipOnboardingAsGuest()
                                navController.navigate("main") {
                                    popUpTo("onboarding") { inclusive = true }
                                }
                            },
                            onFinish = {
                                rootViewModel.finishOnboardingToAuth()
                                navController.navigate("auth") {
                                    popUpTo("onboarding") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("auth") {
                        AuthScreen(
                            onBack = {
                                if (!navController.popBackStack()) {
                                    rootViewModel.skipOnboardingAsGuest()
                                    navController.navigate("main") {
                                        popUpTo("auth") { inclusive = true }
                                    }
                                }
                            },
                            onAuthenticated = {
                                navController.navigate("main") {
                                    popUpTo("auth") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("main") {
                        MainTabbedShell(
                            audioState = audioState,
                            onOpenBook = { bookId -> navController.navigate("book/$bookId") },
                            onOpenReader = { bookId, mode ->
                                navController.navigate("reader/$bookId/${mode.name}")
                            },
                            onExpandAudio = { rootViewModel.audiobookController.setSheetExpanded(true) },
                            onToggleAudio = { rootViewModel.audiobookController.togglePlayPause() },
                            onCloseAudio = { rootViewModel.audiobookController.stopAndDismiss() },
                            onSignedOut = {
                                navController.navigate("auth") {
                                    popUpTo("main") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = "book/{bookId}",
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType })
                    ) {
                        BookDetailScreen(
                            onBack = { navController.popBackStack() },
                            onOpenReader = { bookId, mode ->
                                navController.navigate("reader/$bookId/${mode.name}")
                            },
                            onListenAudiobook = { book ->
                                rootViewModel.audiobookController.playBook(book, openSheet = true)
                            },
                            onRelatedBookClick = { relatedId ->
                                navController.navigate("book/$relatedId")
                            }
                        )
                    }

                    composable(
                        route = "reader/{bookId}/{mode}",
                        arguments = listOf(
                            navArgument("bookId") { type = NavType.StringType },
                            navArgument("mode") { type = NavType.StringType }
                        )
                    ) {
                        BookReaderScreen(
                            onClose = { navController.popBackStack() }
                        )
                    }
                }

                // Global Full Audiobook Player Modal Sheet
                if (audioState.isSheetExpanded && audioState.book != null) {
                    FullAudioPlayerSheet(
                        state = audioState,
                        onDismiss = { rootViewModel.audiobookController.setSheetExpanded(false) },
                        onTogglePlayPause = { rootViewModel.audiobookController.togglePlayPause() },
                        onSeekTo = { rootViewModel.audiobookController.seekTo(it) },
                        onSkipBy = { rootViewModel.audiobookController.skipBy(it) },
                        onPreviousTrack = { rootViewModel.audiobookController.previousTrack() },
                        onNextTrack = { rootViewModel.audiobookController.nextTrack() },
                        onSelectTrack = { rootViewModel.audiobookController.selectTrack(it) },
                        onCycleSpeed = { rootViewModel.audiobookController.cycleSpeed() },
                        onSetSleepTimer = { rootViewModel.audiobookController.setSleepTimer(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabbedShell(
    audioState: com.booknest.android.audio.AudioPlayerState,
    onOpenBook: (String) -> Unit,
    onOpenReader: (String, ReaderMode) -> Unit,
    onExpandAudio: () -> Unit,
    onToggleAudio: () -> Unit,
    onCloseAudio: () -> Unit,
    onSignedOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(MainTab.HOME) }
    var searchPresetMode by remember { mutableStateOf<SearchFilterMode?>(null) }
    var searchPresetSubject by remember { mutableStateOf<String?>(null) }
    var searchPresetAuthor by remember { mutableStateOf<String?>(null) }
    var searchPresetNonce by remember { mutableIntStateOf(0) }

    val extraBottomPad = if (audioState.isActive) 84.dp else 12.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasLight)
            .statusBarsPadding()
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                MainTab.HOME -> HomeScreen(
                    onBookClick = onOpenBook,
                    onSearchBarClick = { selectedTab = MainTab.SEARCH },
                    onAuthorClick = { authorName ->
                        searchPresetMode = SearchFilterMode.ALL
                        searchPresetSubject = ""
                        searchPresetAuthor = authorName
                        searchPresetNonce++
                        selectedTab = MainTab.SEARCH
                    },
                    onExploreFilterClick = { mode, subject ->
                        searchPresetMode = mode
                        searchPresetSubject = subject
                        searchPresetAuthor = ""
                        searchPresetNonce++
                        selectedTab = MainTab.SEARCH
                    },
                    onOpenReader = onOpenReader,
                    contentBottomPadding = extraBottomPad
                )

                MainTab.LIBRARY -> MyLibraryScreen(
                    onBookClick = onOpenBook,
                    onResumeBook = onOpenReader,
                    contentBottomPadding = extraBottomPad
                )

                MainTab.SEARCH -> SearchDiscoverScreen(
                    onBookClick = onOpenBook,
                    presetMode = searchPresetMode,
                    presetSubject = searchPresetSubject,
                    presetAuthor = searchPresetAuthor,
                    presetNonce = searchPresetNonce,
                    contentBottomPadding = extraBottomPad
                )

                MainTab.PROFILE -> ProfileSourcesScreen(
                    onOpenSubject = { subject ->
                        searchPresetMode = SearchFilterMode.ALL
                        searchPresetSubject = subject
                        searchPresetAuthor = ""
                        searchPresetNonce++
                        selectedTab = MainTab.SEARCH
                    },
                    onOpenAuthor = { author ->
                        searchPresetMode = SearchFilterMode.ALL
                        searchPresetSubject = ""
                        searchPresetAuthor = author
                        searchPresetNonce++
                        selectedTab = MainTab.SEARCH
                    },
                    onOpenBook = onOpenBook,
                    onSignedOut = onSignedOut,
                    contentBottomPadding = extraBottomPad
                )
            }

            if (audioState.isActive) {
                MiniAudioPlayerBar(
                    state = audioState,
                    onExpand = onExpandAudio,
                    onTogglePlayPause = onToggleAudio,
                    onClose = onCloseAudio,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Exact 4-tab Bottom Navigation Bar matching BookNest screenshot 3
        Surface(color = SurfaceWhite, shadowElevation = 6.dp) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = DividerLight, thickness = 0.8.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MainTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = tab }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (active) tab.iconFilled else tab.iconOutline,
                                    contentDescription = tab.label,
                                    tint = if (active) InkPrimary else InkSecondary,
                                    modifier = Modifier.size(23.dp)
                                )
                                if (tab == MainTab.LIBRARY && active) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .offset(x = 11.dp, y = (-8).dp)
                                            .clip(CircleShape)
                                            .background(CoralAccent)
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
