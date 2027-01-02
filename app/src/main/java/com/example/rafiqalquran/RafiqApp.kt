package com.example.rafiqalquran

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.data.RafiqContainer
import com.example.rafiqalquran.data.RafiqContainerProvider
import com.example.rafiqalquran.data.dhikr.DhikrActivity
import com.example.rafiqalquran.data.hadith.DailyHadithCatalog
import com.example.rafiqalquran.data.prayer.AndroidDeviceLocationProvider
import com.example.rafiqalquran.data.preferences.AppSettings
import com.example.rafiqalquran.data.preferences.MushafReadingMode
import com.example.rafiqalquran.data.quran.DailyVerseSelector
import com.example.rafiqalquran.data.quran.KfgqpcPageIndex
import com.example.rafiqalquran.data.quran.QuranContent
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.reading.ReadingActivity
import com.example.rafiqalquran.startup.StartupRecoveryCoordinator
import com.example.rafiqalquran.ui.quran.BookmarksScreen
import com.example.rafiqalquran.ui.quran.GoToDialog
import com.example.rafiqalquran.ui.quran.QuranBottomBar
import com.example.rafiqalquran.ui.quran.QuranBottomDestination
import com.example.rafiqalquran.ui.quran.QuranHomeScreen
import com.example.rafiqalquran.ui.quran.QuranIndexScreen
import com.example.rafiqalquran.ui.quran.QuranNavigationState
import com.example.rafiqalquran.ui.quran.QuranReadingSession
import com.example.rafiqalquran.ui.quran.QuranScreen
import com.example.rafiqalquran.ui.quran.prayer.rememberPrayerHomeState
import com.example.rafiqalquran.ui.quran.QuranTab
import com.example.rafiqalquran.ui.quran.ResolvedPosition
import com.example.rafiqalquran.ui.quran.SurahReaderScreen
import com.example.rafiqalquran.ui.quran.mushaf.MushafReaderScreen
import com.example.rafiqalquran.ui.startup.RafiqStartupGate
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import com.example.rafiqalquran.ui.theme.RafiqSizes
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Application root.
 *
 * Startup recovery runs behind [RafiqStartupGate], so nothing reads user data until a pending
 * restore from a previous session has been completed or explicitly blocked.
 */
@Composable
fun RafiqApp(
    startupCoordinator: StartupRecoveryCoordinator,
    container: RafiqContainer,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        RafiqStartupGate(coordinator = startupCoordinator, modifier = modifier) {
            QuranExperience(container = container)
        }
    }
}

/**
 * Application root without startup recovery, used by previews and by tests that host the UI
 * directly. Production entry points must use the coordinator overload.
 */
@Composable
fun RafiqApp(container: RafiqContainer, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        QuranExperience(container = container, modifier = modifier)
    }
}

/** Startup-recovery host that resolves the shared repositories itself. */
@Composable
fun RafiqApp(startupCoordinator: StartupRecoveryCoordinator, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember(context) { RafiqContainerProvider.get(context) }
    RafiqApp(startupCoordinator = startupCoordinator, container = container, modifier = modifier)
}

/** Resolves the shared repositories, so a host that has no container can still render the app. */
@Composable
fun RafiqApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember(context) { RafiqContainerProvider.get(context) }
    RafiqApp(container = container, modifier = modifier)
}

private sealed interface ContentState {
    data object Loading : ContentState
    data class Ready(val content: QuranContent) : ContentState
    data object Failed : ContentState
}

@Composable
private fun QuranExperience(container: RafiqContainer, modifier: Modifier = Modifier) {
    var attempt by remember { mutableIntStateOf(0) }
    val state by produceState<ContentState>(ContentState.Loading, container, attempt) {
        value = ContentState.Loading
        value = try {
            ContentState.Ready(container.quran.content())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            ContentState.Failed
        }
    }

    when (val current = state) {
        ContentState.Loading -> CenteredMessage(
            message = stringResource(R.string.quran_loading),
            showProgress = true,
            modifier = modifier,
        )

        ContentState.Failed -> CenteredMessage(
            message = stringResource(R.string.quran_load_failed),
            showProgress = false,
            modifier = modifier,
            action = {
                Button(onClick = { attempt++ }) {
                    Text(text = stringResource(R.string.quran_load_retry))
                }
            },
        )

        is ContentState.Ready -> QuranNavigation(
            content = current.content,
            container = container,
            modifier = modifier,
        )
    }
}

@Composable
private fun QuranNavigation(
    content: QuranContent,
    container: RafiqContainer,
    modifier: Modifier = Modifier,
) {
    val session = remember(content, container) {
        QuranReadingSession(
            content = content,
            progress = container.readingProgress,
            bookmarks = container.bookmarks,
        )
    }
    val context = LocalContext.current
    // Scoped to the navigation host rather than to one screen, so a save started as the user
    // leaves a screen is not cancelled by that screen leaving the composition.
    val scope = rememberCoroutineScope()

    var navigation by rememberSaveable(stateSaver = QuranNavigationState.Saver) {
        mutableStateOf(QuranNavigationState())
    }

    val readingActivity by container.readingActivity.activity.collectAsState(
        initial = ReadingActivity.empty(),
    )
    val dhikrActivity by container.dhikrActivity.activity.collectAsState(
        initial = DhikrActivity.empty(),
    )
    val appSettings by container.settings.settings.collectAsState(initial = AppSettings())
    val needsPageIndex = navigation.screen == QuranScreen.Reader ||
        navigation.screen == QuranScreen.Mushaf
    val pageIndexState by produceState<KfgqpcPageIndex?>(
        initialValue = null,
        container,
        needsPageIndex,
    ) {
        if (!needsPageIndex) return@produceState
        value = try {
            container.mushafPages.pageIndex()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            null
        }
    }
    val pageIndex = pageIndexState

    val recordPrintedPage: suspend (QuranReference) -> Unit = { reference ->
        pageIndex?.let { index ->
            session.printedPageOf(index, reference)?.let { page ->
                container.readingActivity.recordPageVisit(page)
            }
        }
    }

    BackHandler(enabled = navigation.screen != QuranScreen.Home) { navigation = navigation.back() }

    val activeTab = navigation.activeTab
    val tabStateHolder = rememberSaveableStateHolder()

    if (activeTab != null) {
        Scaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                QuranBottomBar(
                    activeDestination = QuranBottomDestination.Home,
                    onSelectDestination = { destination ->
                        when (destination) {
                            QuranBottomDestination.Home ->
                                navigation = navigation.selectTab(QuranTab.Home)
                            QuranBottomDestination.Mushaf ->
                                navigation = navigation.openMushaf(appSettings.mushafLastPage)
                            else -> Unit
                        }
                    },
                )
            },
        ) { innerPadding ->
            tabStateHolder.SaveableStateProvider(navigation.screen.name) {
                when (navigation.screen) {
                    QuranScreen.Home -> {
                        val record by session.observePosition().collectAsState(initial = null)
                        val reference = session.resolvePosition(record)
                        val homePageIndexState by produceState<KfgqpcPageIndex?>(
                            initialValue = null,
                            container,
                            reference,
                        ) {
                            if (reference == null) return@produceState
                            value = try {
                                container.mushafPages.pageIndex()
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (error: Exception) {
                                null
                            }
                        }
                        val savedPosition = reference?.let { position ->
                            session.surahOf(position)?.let { surah ->
                                ResolvedPosition(
                                    reference = position,
                                    surahNameArabic = surah.nameArabic,
                                    printedPage = homePageIndexState?.let { index ->
                                        session.printedPageOf(index, position)
                                    },
                                )
                            }
                        }
                        val bookmarks by session.observeBookmarks()
                            .collectAsState(initial = emptyList())
                        val prayerState = rememberPrayerHomeState(
                            preferencesRepository = container.prayerPreferences,
                            locationProvider = remember(context) {
                                AndroidDeviceLocationProvider(context)
                            },
                        )
                        val dailyDate = prayerState.ui.schedule?.date ?: LocalDate.now()
                        val dailyVerse = remember(content, dailyDate) {
                            DailyVerseSelector.forDate(content, dailyDate)
                        }
                        val dailyHadith = remember(dailyDate) {
                            DailyHadithCatalog.forDate(dailyDate)
                        }

                        QuranHomeScreen(
                            savedPosition = savedPosition,
                            mushafLastPage = appSettings.mushafLastPage,
                            surahCount = session.surahs.size,
                            bookmarkCount = bookmarks.size,
                            themeMode = appSettings.themeMode,
                            readingActivity = readingActivity,
                            prayerState = prayerState,
                            dailyVerse = dailyVerse,
                            dailyHadith = dailyHadith,
                            dhikrActivity = dhikrActivity,
                            onDhikrIncrement = {
                                scope.launch { container.dhikrActivity.increment() }
                            },
                            onDhikrUndo = {
                                scope.launch { container.dhikrActivity.undo() }
                            },
                            onDhikrReset = {
                                scope.launch {
                                    container.dhikrActivity.resetToday(confirmed = true)
                                }
                            },
                            onContinueReading = { position ->
                                navigation = navigation.continueReading(position)
                            },
                            onStartReading = { navigation = navigation.openSurah(1) },
                            onOpenSurahs = {
                                navigation = navigation.selectTab(QuranTab.QuranIndex)
                            },
                            onOpenBookmarks = {
                                navigation = navigation.selectTab(QuranTab.Bookmarks)
                            },
                            onOpenMushaf = {
                                navigation = navigation.openMushaf(appSettings.mushafLastPage)
                            },
                            onThemeModeChange = { mode ->
                                scope.launch { container.settings.setThemeMode(mode) }
                            },
                            onDailyGoalChange = { goal ->
                                scope.launch { container.readingActivity.setDailyGoalPages(goal) }
                            },
                            onOpenDailyVerse = { reference ->
                                navigation = navigation.continueReading(reference)
                            },
                            modifier = Modifier.padding(innerPadding),
                        )
                    }

                    QuranScreen.QuranIndex -> QuranIndexScreen(
                        surahs = session.surahs,
                        onOpenSurah = { surah -> navigation = navigation.openSurah(surah) },
                        modifier = Modifier.padding(innerPadding),
                    )

                    QuranScreen.Bookmarks -> {
                        val bookmarks by session.observeBookmarks()
                            .collectAsState(initial = emptyList())
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            BookmarksScreen(
                                bookmarks = bookmarks,
                                onOpen = { reference -> navigation = navigation.openBookmark(reference) },
                                onRemove = { id -> scope.launch { session.removeBookmark(id) } },
                                onBack = { navigation = navigation.back() },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = RafiqSizes.contentMaxWidth)
                                    .fillMaxWidth(),
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    } else {
        when (navigation.screen) {
            QuranScreen.Reader -> {
                val surah = session.surah(navigation.readerSurah)
                if (surah == null) {
                    navigation = navigation.back()
                } else {
                    val navigator = session.navigator
                    val previousSurah = navigator.previousSurah(surah.index)
                    val nextSurah = navigator.nextSurah(surah.index)
                    val ayahs = remember(surah.index) { session.ayahsOf(surah.index) }
                    val bookmarked by session.observeBookmarkedReferences()
                        .collectAsState(initial = emptySet())
                    var showGoTo by rememberSaveable { mutableStateOf(false) }

                    // Record the position as soon as the reader lands on it, so the last position
                    // survives an immediate exit instead of waiting for the scroll to settle. The key
                    // is saved too: on a configuration change the reader is restored rather than
                    // navigated, so it must not replace a real position with the surah's first ayah.
                    var recordedNavigation by rememberSaveable { mutableStateOf<String?>(null) }
                    LaunchedEffect(navigation.readerSurah, navigation.readerTargetAyah) {
                        val key = "${navigation.readerSurah}:${navigation.readerTargetAyah}"
                        if (recordedNavigation == key) return@LaunchedEffect
                        recordedNavigation = key
                        val target = navigation.readerTarget
                            ?: session.firstAyahOf(navigation.readerSurah)
                        if (target != null) session.savePosition(target)
                    }
                    LaunchedEffect(navigation.readerSurah, navigation.readerTargetAyah, pageIndex) {
                        if (pageIndex == null) return@LaunchedEffect
                        val target = navigation.readerTarget
                            ?: session.firstAyahOf(navigation.readerSurah)
                            ?: return@LaunchedEffect
                        recordPrintedPage(target)
                    }

                    SurahReaderScreen(
                        surah = surah,
                        ayahs = ayahs,
                        opening = session.openingOf(surah.index),
                        initialTarget = navigation.readerTarget,
                        bookmarked = bookmarked,
                        previousSurah = previousSurah,
                        nextSurah = nextSurah,
                        onBack = { navigation = navigation.back() },
                        onPreviousSurah = { previousSurah?.let { navigation = navigation.readerTo(it) } },
                        onNextSurah = { nextSurah?.let { navigation = navigation.readerTo(it) } },
                        onOpenGoTo = { showGoTo = true },
                        onToggleBookmark = { reference ->
                            scope.launch { session.toggleBookmark(reference) }
                        },
                        onPositionChanged = { reference ->
                            scope.launch {
                                session.savePosition(reference)
                                recordPrintedPage(reference)
                            }
                        },
                        modifier = modifier,
                    )

                    if (showGoTo) {
                        GoToDialog(
                            navigator = navigator,
                            initialSurah = surah.index,
                            onDismiss = { showGoTo = false },
                            onNavigate = { reference ->
                                showGoTo = false
                                navigation = navigation.goTo(reference)
                            },
                        )
                    }
                }
            }

            QuranScreen.Mushaf -> {
                if (pageIndex == null) {
                    CenteredMessage(
                        message = stringResource(R.string.quran_loading),
                        showProgress = true,
                        modifier = modifier,
                    )
                } else {
                    MushafReaderScreen(
                        pageIndex = pageIndex,
                        content = content,
                        initialPage = navigation.mushafPage,
                        mode = appSettings.mushafReadingMode,
                        onModeChange = { mode ->
                            scope.launch { container.settings.setMushafReadingMode(mode) }
                        },
                        onPageChanged = { page ->
                            navigation = navigation.mushafTo(page)
                            scope.launch {
                                container.settings.setMushafLastPage(page)
                                container.readingActivity.recordPageVisit(page)
                            }
                        },
                        onOpenAyah = { reference -> navigation = navigation.goTo(reference) },
                        onBack = { navigation = navigation.back() },
                        modifier = modifier,
                    )
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun CenteredMessage(
    message: String,
    showProgress: Boolean,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showProgress) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(24.dp))
            action()
        }
    }
}
