package com.example.rafiqalquran

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.data.RafiqContainer
import com.example.rafiqalquran.data.RafiqContainerProvider
import com.example.rafiqalquran.data.quran.QuranContent
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.RevelationType
import com.example.rafiqalquran.data.quran.SurahInfo
import com.example.rafiqalquran.startup.StartupRecoveryCoordinator
import com.example.rafiqalquran.ui.quran.BookmarksScreen
import com.example.rafiqalquran.ui.quran.QuranHomeScreen
import com.example.rafiqalquran.ui.quran.QuranReadingSession
import com.example.rafiqalquran.ui.quran.ResolvedPosition
import com.example.rafiqalquran.ui.quran.SurahReaderScreen
import com.example.rafiqalquran.ui.startup.RafiqStartupGate
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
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

private enum class QuranScreen { Home, Reader, Bookmarks }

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
    // Scoped to the navigation host rather than to one screen, so a save started as the user
    // leaves a screen is not cancelled by that screen leaving the composition.
    val scope = rememberCoroutineScope()

    var screen by rememberSaveable { mutableStateOf(QuranScreen.Home) }
    var readerSurah by rememberSaveable { mutableIntStateOf(1) }
    var readerTargetAyah by rememberSaveable { mutableIntStateOf(0) }

    fun openReader(surah: Int, ayah: Int) {
        readerSurah = surah
        readerTargetAyah = ayah
        screen = QuranScreen.Reader
    }

    BackHandler(enabled = screen != QuranScreen.Home) { screen = QuranScreen.Home }

    when (screen) {
        QuranScreen.Home -> {
            val record by session.observePosition().collectAsState(initial = null)
            val reference = session.resolvePosition(record)
            val savedPosition = reference?.let { position ->
                session.surahOf(position)?.let { surah ->
                    ResolvedPosition(reference = position, surahNameArabic = surah.nameArabic)
                }
            }
            QuranHomeScreen(
                surahs = session.surahs,
                savedPosition = savedPosition,
                onContinueReading = { position -> openReader(position.surah, position.ayah) },
                onOpenSurah = { surah -> openReader(surah, 0) },
                onOpenBookmarks = { screen = QuranScreen.Bookmarks },
                modifier = modifier,
            )
        }

        QuranScreen.Reader -> {
            val surah = session.surah(readerSurah)
            if (surah == null) {
                screen = QuranScreen.Home
            } else {
                val ayahs = remember(surah.index) { session.ayahsOf(surah.index) }
                val bookmarked by session.observeBookmarkedReferences()
                    .collectAsState(initial = emptySet())
                SurahReaderScreen(
                    surah = surah,
                    ayahs = ayahs,
                    opening = session.openingOf(surah.index),
                    initialTarget = if (readerTargetAyah > 0) {
                        QuranReference(readerSurah, readerTargetAyah)
                    } else {
                        null
                    },
                    bookmarked = bookmarked,
                    onBack = { screen = QuranScreen.Home },
                    onToggleBookmark = { reference ->
                        scope.launch { session.toggleBookmark(reference) }
                    },
                    onPositionChanged = { reference ->
                        scope.launch { session.savePosition(reference) }
                    },
                    modifier = modifier,
                )
            }
        }

        QuranScreen.Bookmarks -> {
            val bookmarks by session.observeBookmarks().collectAsState(initial = emptyList())
            BookmarksScreen(
                bookmarks = bookmarks,
                onOpen = { reference -> openReader(reference.surah, reference.ayah) },
                onRemove = { id -> scope.launch { session.removeBookmark(id) } },
                onBack = { screen = QuranScreen.Home },
                modifier = modifier,
            )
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

@Preview(showBackground = true, locale = "ar", heightDp = 720)
@Composable
private fun QuranHomePreview() {
    RafiqAlQuranTheme {
        QuranHomeScreen(
            surahs = previewSurahs,
            savedPosition = null,
            onContinueReading = {},
            onOpenSurah = {},
            onOpenBookmarks = {},
        )
    }
}

/** Two real entries from the canonical metadata, so the preview shows the shipped values. */
private val previewSurahs = listOf(
    SurahInfo(
        index = 1,
        nameArabic = "الفاتحة",
        nameTransliteration = "Al-Faatiha",
        nameEnglish = "The Opening",
        ayahCount = 7,
        revelationType = RevelationType.MECCAN,
        revelationOrder = 5,
        rukuCount = 1,
    ),
    SurahInfo(
        index = 2,
        nameArabic = "البقرة",
        nameTransliteration = "Al-Baqara",
        nameEnglish = "The Cow",
        ayahCount = 286,
        revelationType = RevelationType.MEDINAN,
        revelationOrder = 87,
        rukuCount = 40,
    ),
)
