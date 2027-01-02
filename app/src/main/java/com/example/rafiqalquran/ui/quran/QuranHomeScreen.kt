package com.example.rafiqalquran.ui.quran

import android.content.Context
import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.dhikr.DhikrActivity
import com.example.rafiqalquran.data.hadith.DailyHadithCatalog
import com.example.rafiqalquran.data.hadith.HadithEntry
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.quran.DailyVerse
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.reading.DEFAULT_DAILY_GOAL_PAGES
import com.example.rafiqalquran.data.reading.MAX_DAILY_GOAL_PAGES
import com.example.rafiqalquran.data.reading.ReadingActivity
import com.example.rafiqalquran.ui.quran.dhikr.DailyDhikrCard
import com.example.rafiqalquran.ui.quran.dhikr.DailyJourneyCard
import com.example.rafiqalquran.ui.quran.hadith.DailyHadithCard
import com.example.rafiqalquran.ui.quran.prayer.PrayerHomeState
import com.example.rafiqalquran.ui.quran.prayer.PrayerSummaryCard
import com.example.rafiqalquran.ui.theme.HeroCredit
import com.example.rafiqalquran.ui.theme.HeroScrim
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing
import com.example.rafiqalquran.ui.theme.WarmSand
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A saved position that resolved to a real verse of the bundled edition. */
data class ResolvedPosition(
    val reference: QuranReference,
    val surahNameArabic: String,
    /** The verified KFGQPC printed page when the page index has resolved it. */
    val printedPage: Int? = null,
)

/** Stable semantics tags for the dashboard actions, used by Compose tests. */
object HomeTestTags {
    const val Root = "home_root"
    const val List = "home_list"
    const val Hero = "home_hero"
    const val Continue = "home_continue_action"
    const val Start = "home_start_action"
    const val Mushaf = "home_mushaf_action"
    const val QuickSurahs = "home_quick_surahs"
    const val QuickBookmarks = "home_quick_bookmarks"
    const val Theme = "home_theme"
    const val DailyProgress = "home_daily_progress"
    const val GoalEdit = "home_daily_goal_edit"
    const val GoalConfirm = "home_daily_goal_confirm"
    const val GoalCancel = "home_daily_goal_cancel"
    const val StreakInfo = "home_streak_info"
    const val StreakInfoClose = "home_streak_info_close"
    const val FutureSections = "home_future_sections"
    const val FutureRail = "home_future_rail"
    const val FutureSectionPrefix = "home_future_"
    const val Prayer = "home_prayer"
    const val PrayerRefresh = "home_prayer_refresh"
    const val PrayerSettings = "home_prayer_settings"
    const val PrayerSettingsIcon = "home_prayer_settings_icon"
    const val PrayerActivate = "home_prayer_activate"
    const val PrayerManual = "home_prayer_manual"
    const val PrayerSheetLocation = "home_prayer_sheet_location"
    const val PrayerSheetClose = "home_prayer_sheet_close"
    const val PrayerCountdown = "home_prayer_countdown"
    const val PrayerSunrise = "home_prayer_sunrise"
    const val PrayerTimePrefix = "home_prayer_time_"
    const val DailyVerse = "home_daily_verse"
    const val DailyVerseOpen = "home_daily_verse_open"
    const val Hadith = "home_hadith"
    const val HadithTitle = "home_hadith_title"
    const val HadithText = "home_hadith_text"
    const val HadithNarrator = "home_hadith_narrator"
    const val HadithSourceSummary = "home_hadith_source_summary"
    const val HadithSource = "home_hadith_source"
    const val HadithSourceDialog = "home_hadith_source_dialog"
    const val HadithSourceCollection = "home_hadith_source_collection"
    const val HadithSourceReference = "home_hadith_source_reference"
    const val HadithSourceClose = "home_hadith_source_close"
    const val Dhikr = "home_dhikr"
    const val DhikrText = "home_dhikr_text"
    const val DhikrSourceSummary = "home_dhikr_source_summary"
    const val DhikrCount = "home_dhikr_count"
    const val DhikrProgress = "home_dhikr_progress"
    const val DhikrIncrement = "home_dhikr_increment"
    const val DhikrUndo = "home_dhikr_undo"
    const val DhikrReset = "home_dhikr_reset"
    const val DhikrResetConfirm = "home_dhikr_reset_confirm"
    const val DhikrResetCancel = "home_dhikr_reset_cancel"
    const val DhikrSource = "home_dhikr_source"
    const val DhikrSourceClose = "home_dhikr_source_close"
    const val DhikrSourceWordingNote = "home_dhikr_source_wording_note"
    const val Journey = "home_journey"
}

/**
 * The main reading-first dashboard.
 *
 * Every value shown here is passed in from real application state: the saved text position is
 * resolved against the canonical corpus, the printed page comes from the verified KFGQPC index,
 * the Mushaf page comes from the persisted setting, and the surah/bookmark counts come from those
 * repositories. Future sections are clearly labelled previews with no click action. The daily verse
 * comes from the same immutable canonical corpus, the daily Hadith comes from its own read-only
 * bundled catalog, and the prayer card is calculated locally from the selected location.
 */
@Composable
fun QuranHomeScreen(
    savedPosition: ResolvedPosition?,
    mushafLastPage: Int,
    surahCount: Int,
    bookmarkCount: Int,
    themeMode: ThemeMode,
    readingActivity: ReadingActivity,
    onContinueReading: (QuranReference) -> Unit,
    onStartReading: () -> Unit,
    onOpenSurahs: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenMushaf: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDailyGoalChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    prayerState: PrayerHomeState? = null,
    dailyVerse: DailyVerse? = null,
    dailyHadith: HadithEntry? = null,
    onOpenDailyVerse: (QuranReference) -> Unit = {},
    dhikrActivity: DhikrActivity? = null,
    onDhikrIncrement: () -> Unit = {},
    onDhikrUndo: () -> Unit = {},
    onDhikrReset: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(HomeTestTags.Root),
    ) {
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .testTag(HomeTestTags.List)
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .widthIn(max = RafiqSizes.contentMaxWidth)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = RafiqSpacing.page,
                end = RafiqSpacing.page,
                top = RafiqSpacing.lg,
                bottom = RafiqSpacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(RafiqSpacing.lg),
        ) {
            item {
                HomeHeader(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
            }
            item { KaabaHero() }
            prayerState?.let { state ->
                item { PrayerSummaryCard(state = state) }
            }
            item {
                ContinueReadingCard(
                    savedPosition = savedPosition,
                    onContinue = { savedPosition?.let { onContinueReading(it.reference) } },
                    onStart = onStartReading,
                )
            }
            item {
                MushafShortcutCard(
                    lastPage = mushafLastPage,
                    onOpenMushaf = onOpenMushaf,
                )
            }
            item {
                DailyProgressCard(
                    activity = readingActivity,
                    onDailyGoalChange = onDailyGoalChange,
                )
            }
            item {
                DailyVerseCard(
                    verse = dailyVerse,
                    onOpenVerse = onOpenDailyVerse,
                )
            }
            dailyHadith?.let { hadith ->
                item(key = "home_hadith") {
                    DailyHadithCard(entry = hadith)
                }
            }
            dhikrActivity?.let { activity ->
                item(key = "home_dhikr") {
                    DailyDhikrCard(
                        activity = activity,
                        onIncrement = onDhikrIncrement,
                        onUndo = onDhikrUndo,
                        onReset = onDhikrReset,
                    )
                }
            }
            item(key = "home_journey") {
                DailyJourneyCard(
                    readingActivity = readingActivity,
                    dhikrActivity = dhikrActivity,
                )
            }
            item {
                QuickAccess(
                    surahCount = surahCount,
                    bookmarkCount = bookmarkCount,
                    onOpenSurahs = onOpenSurahs,
                    onOpenBookmarks = onOpenBookmarks,
                )
            }
            item { FutureSectionsPreview() }
        }
    }
}

@Composable
private fun HomeHeader(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f),
            ),
            modifier = Modifier.size(RafiqSizes.headerLogo),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(10.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = RafiqSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.home_header_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .padding(top = RafiqSpacing.sm)
                    .width(RafiqSizes.heroAccentWidth)
                    .height(RafiqSizes.heroAccentHeight)
                    .background(MaterialTheme.colorScheme.tertiary)
                    .clip(RoundedCornerShape(RafiqRadii.pill)),
            )
        }
        ThemeModeMenu(themeMode = themeMode, onThemeModeChange = onThemeModeChange)
    }
}

@Composable
private fun ThemeModeMenu(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(RafiqSizes.minTouchTarget).testTag(HomeTestTags.Theme),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_brightness),
                contentDescription = stringResource(R.string.home_theme),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ThemeMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = themeModeLabel(mode),
                            fontWeight = if (mode == themeMode) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (mode == themeMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    },
                    onClick = {
                        expanded = false
                        if (mode != themeMode) onThemeModeChange(mode)
                    },
                )
            }
        }
    }
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
        ThemeMode.AMOLED -> R.string.theme_amoled
    },
)

@Composable
private fun KaabaHero() {
    val context = LocalContext.current
    val density = LocalDensity.current
    val windowHeight = with(density) {
        LocalWindowInfo.current.containerSize.height.toDp()
    }
    val shape = RoundedCornerShape(RafiqRadii.hero)
    val heroDescription = stringResource(R.string.home_hero_content_desc)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f), shape)
            .clip(shape)
            .testTag(HomeTestTags.Hero),
    ) {
        val availableHeight = if (maxHeight < windowHeight) maxHeight else windowHeight
        val heroHeightDp = heroHeight(maxWidth, availableHeight, density.fontScale)
        val targetWidth = with(density) { maxWidth.roundToPx() }
        val targetHeight = with(density) { heroHeightDp.roundToPx() }
        val key = remember(targetWidth, targetHeight) {
            HeroKey(width = targetWidth, height = targetHeight)
        }
        val bitmap by produceState<HeroBitmap?>(
            initialValue = HeroImageCache.get(key),
            key,
        ) {
            if (value == null) {
                HeroImageCache.retainOnly(key)
                val decoded = withContext(Dispatchers.IO) {
                    decodeHero(context, targetWidth, targetHeight)
                }
                if (decoded != null) HeroImageCache.put(key, decoded)
                value = decoded
            }
        }
        val image = bitmap?.image
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeightDp),
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = heroDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary)
                        .semantics { contentDescription = heroDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_launcher_monochrome),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f),
                        modifier = Modifier.size(64.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Transparent, HeroScrim),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(RafiqSpacing.xl),
            ) {
                Box(
                    modifier = Modifier
                        .width(RafiqSizes.heroAccentWidth)
                        .height(RafiqSizes.heroAccentHeight)
                        .background(MaterialTheme.colorScheme.tertiary)
                        .clip(RoundedCornerShape(RafiqRadii.pill)),
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(R.string.home_hero_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = WarmSand,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.xs))
                Text(
                    text = stringResource(R.string.home_hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmSand.copy(alpha = 0.86f),
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(R.string.home_hero_credit),
                    style = MaterialTheme.typography.labelSmall,
                    color = HeroCredit,
                )
            }
        }
    }
}

internal val HeroMinHeight = 220.dp
internal val HeroMaxHeight = 360.dp

/**
 * Keeps the hero prominent without letting decoration push the reading actions below a short
 * viewport. Width drives the portrait proportion; the viewport cap protects landscape and large
 * font-scale devices.
 */
internal fun heroHeight(
    width: Dp,
    availableHeight: Dp,
    fontScale: Float = 1f,
): Dp {
    val widthBased = width * 0.86f
    val heightBased = if (availableHeight < 1000.dp) availableHeight * 0.44f else HeroMaxHeight
    val minHeight = HeroMinHeight * fontScale.coerceIn(1f, 1.4f)
    return widthBased.coerceAtMost(heightBased).coerceIn(minHeight, HeroMaxHeight)
}

internal data class HeroKey(val width: Int, val height: Int)

internal data class HeroBitmap(
    val image: ImageBitmap,
    val allocationBytes: Int,
)

/**
 * A deliberately small byte-bounded LRU. The hero has one visual variant at a time, so
 * [putExclusive] drops older orientation/width variants instead of keeping them warm merely
 * because they still fit under the byte budget.
 */
internal class ByteBoundedLruCache<K, V>(
    private val maxBytes: Int,
    private val sizeOf: (V) -> Int,
) {
    private val entries = LinkedHashMap<K, V>(16, 0.75f, true)
    private var currentBytes = 0

    init {
        require(maxBytes > 0) { "maxBytes must be positive" }
    }

    @Synchronized
    fun get(key: K): V? = entries[key]

    @Synchronized
    fun put(key: K, value: V) {
        entries.remove(key)?.let { currentBytes -= sizeOf(it) }
        entries[key] = value
        currentBytes += sizeOf(value)
        trimToSize()
    }

    @Synchronized
    fun putExclusive(key: K, value: V) {
        clear()
        put(key, value)
    }

    @Synchronized
    fun retainOnly(key: K) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key != key) {
                currentBytes -= sizeOf(entry.value)
                iterator.remove()
            }
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        currentBytes = 0
    }

    @Synchronized
    fun sizeBytes(): Int = currentBytes

    @Synchronized
    fun entryCount(): Int = entries.size

    private fun trimToSize() {
        val iterator = entries.entries.iterator()
        while (currentBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next()
            currentBytes -= sizeOf(eldest.value)
            iterator.remove()
        }
    }
}

/** 10 MiB holds the full 1080×1920 ARGB hero (about 8.3 MB) with headroom, but never two copies. */
internal const val HeroCacheBudgetBytes = 10 * 1024 * 1024

private object HeroImageCache {
    private val cache = ByteBoundedLruCache<HeroKey, HeroBitmap>(HeroCacheBudgetBytes) {
        it.allocationBytes
    }

    fun get(key: HeroKey): HeroBitmap? = cache.get(key)

    fun put(key: HeroKey, bitmap: HeroBitmap) {
        cache.putExclusive(key, bitmap)
    }

    fun retainOnly(key: HeroKey) {
        cache.retainOnly(key)
    }
}

internal fun decodeHero(context: Context, targetWidth: Int, targetHeight: Int): HeroBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.kaaba_hero_18274181, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = heroSampleSize(
                sourceWidth = bounds.outWidth,
                sourceHeight = bounds.outHeight,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
            )
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeResource(
            context.resources,
            R.drawable.kaaba_hero_18274181,
            options,
        ) ?: return null
        HeroBitmap(
            image = bitmap.asImageBitmap(),
            allocationBytes = bitmap.allocationByteCount,
        )
    } catch (missing: Resources.NotFoundException) {
        null
    } catch (io: IOException) {
        null
    } catch (oom: OutOfMemoryError) {
        // The hero is optional. Keep this catch on the decode call only so an allocation failure
        // falls back to the branded panel instead of crashing the home screen.
        null
    }
}

internal fun heroSampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
): Int {
    if (targetWidth <= 0 || targetHeight <= 0) return 1
    if (sourceWidth <= 0 || sourceHeight <= 0) return 1
    return minOf(
        heroAxisSampleSize(sourceWidth, targetWidth),
        heroAxisSampleSize(sourceHeight, targetHeight),
    )
}

private fun heroAxisSampleSize(source: Int, target: Int): Int {
    if (source <= target) return 1
    var sample = 1
    while (source / (sample * 2) >= target) sample *= 2
    return sample
}

@Composable
private fun ContinueReadingCard(
    savedPosition: ResolvedPosition?,
    onContinue: () -> Unit,
    onStart: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
            Text(
                text = stringResource(R.string.home_continue_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.xs))
            Text(
                text = savedPosition?.surahNameArabic ?: stringResource(R.string.home_start_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (savedPosition != null) {
                    stringResource(
                        R.string.home_continue_ayah,
                        arabicIndic(savedPosition.reference.ayah),
                    )
                } else {
                    stringResource(R.string.home_start_hint)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
            )
            savedPosition?.printedPage?.let { printedPage ->
                Text(
                    text = stringResource(
                        R.string.home_continue_page,
                        arabicIndic(printedPage),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = RafiqSpacing.xs),
                )
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            Button(
                onClick = if (savedPosition != null) onContinue else onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(
                        if (savedPosition != null) HomeTestTags.Continue else HomeTestTags.Start,
                    ),
            ) {
                Text(
                    text = if (savedPosition != null) {
                        stringResource(R.string.home_continue_action)
                    } else {
                        stringResource(R.string.home_start_from_fatiha)
                    },
                )
            }
        }
    }
}

@Composable
private fun MushafShortcutCard(
    lastPage: Int,
    onOpenMushaf: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.13f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
                    ),
                    modifier = Modifier.size(RafiqSizes.quickIcon),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_quran),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = RafiqSpacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.home_quick_mushaf),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.home_mushaf_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.home_mushaf_page, arabicIndic(lastPage)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            OutlinedButton(
                onClick = onOpenMushaf,
                modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.Mushaf),
            ) {
                Text(text = stringResource(R.string.home_open_mushaf))
            }
        }
    }
}

@Composable
private fun DailyProgressCard(
    activity: ReadingActivity,
    onDailyGoalChange: (Int) -> Unit,
) {
    var showGoalEditor by rememberSaveable { mutableStateOf(false) }
    var showStreakInfo by rememberSaveable { mutableStateOf(false) }
    val progress = (activity.todayPageCount.toFloat() / activity.goalPages.toFloat())
        .coerceIn(0f, 1f)

    Surface(
        modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.DailyProgress),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.home_daily_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(RafiqSpacing.sm))
                TextButton(
                    onClick = { showGoalEditor = true },
                    modifier = Modifier.testTag(HomeTestTags.GoalEdit),
                ) {
                    Text(text = stringResource(R.string.home_daily_edit_goal))
                }
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Text(
                text = stringResource(
                    R.string.home_daily_progress,
                    arabicIndic(activity.todayPageCount),
                    arabicIndic(activity.goalPages),
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(RafiqRadii.pill))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.tertiary),
                )
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Text(
                text = if (activity.isGoalMet) {
                    stringResource(R.string.home_daily_complete)
                } else {
                    stringResource(
                        R.string.home_daily_remaining,
                        arabicIndic(activity.remainingPages),
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.home_daily_goal,
                    arabicIndic(activity.goalPages),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (activity.completedDays == 0) {
                        Text(
                            text = stringResource(R.string.home_streak_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                R.string.home_streak_current,
                                arabicIndic(activity.currentStreak),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_streak_best,
                                arabicIndic(activity.bestStreak),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = { showStreakInfo = true },
                    modifier = Modifier.testTag(HomeTestTags.StreakInfo),
                ) {
                    Text(text = stringResource(R.string.home_streak_info_action))
                }
            }
        }
    }

    if (showGoalEditor) {
        DailyGoalDialog(
            currentGoal = activity.goalPages,
            onDismiss = { showGoalEditor = false },
            onConfirm = { goal ->
                showGoalEditor = false
                onDailyGoalChange(goal)
            },
        )
    }

    if (showStreakInfo) {
        StreakInfoDialog(onDismiss = { showStreakInfo = false })
    }
}

@Composable
private fun DailyGoalDialog(
    currentGoal: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var goal by rememberSaveable { mutableIntStateOf(currentGoal) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(RafiqSpacing.xl),
            ) {
                Text(
                    text = stringResource(R.string.home_daily_goal_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(R.string.home_daily_goal_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Stepper(
                    label = stringResource(R.string.home_daily_goal_label),
                    value = goal,
                    max = MAX_DAILY_GOAL_PAGES,
                    detail = null,
                    onValue = { goal = it },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag(HomeTestTags.GoalCancel),
                    ) {
                        Text(text = stringResource(R.string.home_daily_goal_cancel))
                    }
                    Spacer(modifier = Modifier.width(RafiqSpacing.sm))
                    Button(
                        onClick = { onConfirm(goal) },
                        modifier = Modifier.testTag(HomeTestTags.GoalConfirm),
                    ) {
                        Text(text = stringResource(R.string.home_daily_goal_confirm))
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakInfoDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(RafiqSpacing.xl),
            ) {
                Text(
                    text = stringResource(R.string.home_streak_info_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.md))
                Text(
                    text = stringResource(R.string.home_streak_info_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.lg))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(HomeTestTags.StreakInfoClose),
                ) {
                    Text(text = stringResource(R.string.home_streak_info_close))
                }
            }
        }
    }
}

@Composable
private fun FutureSectionsPreview() {
    val sections = remember {
        listOf(
            FutureSectionPreview(R.string.future_prayer, R.drawable.ic_prayer, "prayer"),
            FutureSectionPreview(R.string.future_adhkar, R.drawable.ic_adhkar, "adhkar"),
            FutureSectionPreview(R.string.future_audio, R.drawable.ic_audio, "audio"),
            FutureSectionPreview(
                R.string.future_memorization,
                R.drawable.ic_memorization,
                "memorization",
            ),
            FutureSectionPreview(R.string.future_tafsir, R.drawable.ic_tafsir, "tafsir"),
            FutureSectionPreview(R.string.future_hadith, R.drawable.ic_hadith, "hadith"),
            FutureSectionPreview(R.string.future_library, R.drawable.ic_library, "library"),
            FutureSectionPreview(R.string.future_tools, R.drawable.ic_tools, "tools"),
            FutureSectionPreview(R.string.future_hajj, R.drawable.ic_hajj, "hajj"),
            FutureSectionPreview(
                R.string.future_assistant,
                R.drawable.ic_assistant,
                "assistant",
            ),
        )
    }

    Column(modifier = Modifier.testTag(HomeTestTags.FutureSections)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(RafiqSizes.heroAccentWidth)
                    .height(RafiqSizes.heroAccentHeight)
                    .background(MaterialTheme.colorScheme.tertiary)
                    .clip(RoundedCornerShape(RafiqRadii.pill)),
            )
            Spacer(modifier = Modifier.width(RafiqSpacing.sm))
            Column {
                Text(
                    text = stringResource(R.string.home_discovery_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.home_discovery_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(RafiqSpacing.md))
        LazyRow(
            modifier = Modifier.testTag(HomeTestTags.FutureRail),
            horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.md),
            contentPadding = PaddingValues(end = RafiqSpacing.page),
        ) {
            items(items = sections, key = { it.key }) { section ->
                FutureSectionCard(section)
            }
        }
    }
}

@Composable
private fun FutureSectionCard(section: FutureSectionPreview) {
    val title = stringResource(section.titleRes)
    val soon = stringResource(R.string.home_soon)
    Surface(
        modifier = Modifier
            .width(154.dp)
            .heightIn(min = 104.dp)
            .testTag("${HomeTestTags.FutureSectionPrefix}${section.key}")
            .semantics(mergeDescendants = true) {
                contentDescription = "$title، $soon"
            },
        shape = RoundedCornerShape(RafiqRadii.medium),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(RafiqSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RafiqSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(section.iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(RafiqRadii.pill),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = soon,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = RafiqSpacing.sm, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class FutureSectionPreview(
    val titleRes: Int,
    val iconRes: Int,
    val key: String,
)

@Composable
private fun QuickAccess(
    surahCount: Int,
    bookmarkCount: Int,
    onOpenSurahs: () -> Unit,
    onOpenBookmarks: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(RafiqSizes.heroAccentWidth)
                    .height(RafiqSizes.heroAccentHeight)
                    .background(MaterialTheme.colorScheme.tertiary)
                    .clip(RoundedCornerShape(RafiqRadii.pill)),
            )
            Spacer(modifier = Modifier.width(RafiqSpacing.sm))
            Text(
                text = stringResource(R.string.home_section_quick),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(modifier = Modifier.height(RafiqSpacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.md)) {
            QuickTile(
                label = stringResource(R.string.home_quick_surahs),
                supporting = stringResource(R.string.quran_surah_count, arabicIndic(surahCount)),
                iconRes = R.drawable.ic_search,
                tag = HomeTestTags.QuickSurahs,
                onClick = onOpenSurahs,
                modifier = Modifier.weight(1f),
            )
            QuickTile(
                label = stringResource(R.string.home_bookmarks),
                supporting = stringResource(R.string.home_bookmark_count, arabicIndic(bookmarkCount)),
                iconRes = R.drawable.ic_bookmark_outline,
                tag = HomeTestTags.QuickBookmarks,
                onClick = onOpenBookmarks,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickTile(
    label: String,
    supporting: String,
    iconRes: Int,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 112.dp)
            .testTag(tag)
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(RafiqRadii.medium),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(RafiqSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RafiqSpacing.sm),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(RafiqSizes.quickIcon),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(9.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true, locale = "ar", heightDp = 900)
@Composable
private fun QuranHomePreview() {
    RafiqAlQuranTheme {
        QuranHomeScreen(
            savedPosition = ResolvedPosition(QuranReference(2, 255), "البقرة", printedPage = 42),
            mushafLastPage = 145,
            surahCount = 114,
            bookmarkCount = 3,
            themeMode = ThemeMode.SYSTEM,
            readingActivity = ReadingActivity.empty(goalPages = DEFAULT_DAILY_GOAL_PAGES),
            dailyHadith = DailyHadithCatalog.entries.first(),
            onContinueReading = {},
            onStartReading = {},
            onOpenSurahs = {},
            onOpenBookmarks = {},
            onOpenMushaf = {},
            onThemeModeChange = {},
            onDailyGoalChange = {},
        )
    }
}
