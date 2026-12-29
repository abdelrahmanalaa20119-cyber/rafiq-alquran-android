package com.example.rafiqalquran.ui.quran

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.quran.QuranReference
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
)

/** Stable semantics tags for the dashboard actions, used by Compose tests. */
object HomeTestTags {
    const val Root = "home_root"
    const val Continue = "home_continue_action"
    const val Start = "home_start_action"
    const val Mushaf = "home_mushaf_action"
    const val QuickMushaf = "home_quick_mushaf"
    const val QuickSurahs = "home_quick_surahs"
    const val QuickBookmarks = "home_quick_bookmarks"
    const val QuickContinue = "home_quick_continue"
    const val Theme = "home_theme"
}

/**
 * The main reading-first dashboard.
 *
 * Every value shown here is passed in from real application state: the saved text position is
 * resolved against the canonical corpus, the Mushaf page comes from the persisted setting, and the
 * surah/bookmark counts come from those repositories. The daily-content slot is intentionally not
 * rendered until an approved data source exists.
 */
@Composable
fun QuranHomeScreen(
    savedPosition: ResolvedPosition?,
    mushafLastPage: Int,
    surahCount: Int,
    bookmarkCount: Int,
    themeMode: ThemeMode,
    onContinueReading: (QuranReference) -> Unit,
    onStartReading: () -> Unit,
    onOpenSurahs: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenMushaf: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(HomeTestTags.Root),
    ) {
        LazyColumn(
            modifier = Modifier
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
                QuickAccess(
                    savedPosition = savedPosition,
                    mushafLastPage = mushafLastPage,
                    surahCount = surahCount,
                    bookmarkCount = bookmarkCount,
                    onContinue = { savedPosition?.let { onContinueReading(it.reference) } },
                    onStart = onStartReading,
                    onOpenSurahs = onOpenSurahs,
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenMushaf = onOpenMushaf,
                )
            }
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
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.home_header_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
    val shape = RoundedCornerShape(RafiqRadii.hero)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(RafiqSizes.heroHeight)
            .clip(shape),
    ) {
        val targetWidth = with(density) { maxWidth.roundToPx() }
        val bitmap by produceState<ImageBitmap?>(
            initialValue = HeroImageCache.get(targetWidth),
            targetWidth,
        ) {
            if (value == null) {
                val decoded = withContext(Dispatchers.IO) { decodeHero(context, targetWidth) }
                if (decoded != null) HeroImageCache.put(targetWidth, decoded)
                value = decoded
            }
        }
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = stringResource(R.string.home_hero_content_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary),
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

private object HeroImageCache {
    private val cache = LruCache<Int, ImageBitmap>(2)

    fun get(width: Int): ImageBitmap? = cache.get(width)

    fun put(width: Int, bitmap: ImageBitmap) {
        cache.put(width, bitmap)
    }
}

private fun decodeHero(context: Context, targetWidth: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(context.resources, R.drawable.kaaba_hero_18274181, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = heroSampleSize(bounds.outWidth, targetWidth)
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
    }
    val bitmap = try {
        BitmapFactory.decodeResource(context.resources, R.drawable.kaaba_hero_18274181, options)
    } catch (io: IOException) {
        null
    } catch (oom: OutOfMemoryError) {
        null
    } ?: return null
    return bitmap.asImageBitmap()
}

internal fun heroSampleSize(width: Int, targetWidthPx: Int): Int {
    if (targetWidthPx <= 0 || width <= targetWidthPx) return 1
    var sample = 1
    while (width / (sample * 2) >= targetWidthPx) sample *= 2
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
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.lg)) {
            Text(
                text = stringResource(R.string.home_continue_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.xs))
            Text(
                text = savedPosition?.surahNameArabic ?: stringResource(R.string.home_start_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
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
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        Row(
            modifier = Modifier.padding(RafiqSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(RafiqSizes.quickIcon),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_quran),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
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
            OutlinedButton(
                onClick = onOpenMushaf,
                modifier = Modifier.testTag(HomeTestTags.Mushaf),
            ) {
                Text(text = stringResource(R.string.home_open_mushaf))
            }
        }
    }
}

@Composable
private fun QuickAccess(
    savedPosition: ResolvedPosition?,
    mushafLastPage: Int,
    surahCount: Int,
    bookmarkCount: Int,
    onContinue: () -> Unit,
    onStart: () -> Unit,
    onOpenSurahs: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenMushaf: () -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.home_section_quick),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(RafiqSpacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.md)) {
            QuickTile(
                label = stringResource(R.string.home_quick_mushaf),
                supporting = stringResource(R.string.home_mushaf_page, arabicIndic(mushafLastPage)),
                iconRes = R.drawable.ic_quran,
                tag = HomeTestTags.QuickMushaf,
                onClick = onOpenMushaf,
                modifier = Modifier.weight(1f),
            )
            QuickTile(
                label = stringResource(R.string.home_quick_surahs),
                supporting = stringResource(R.string.quran_surah_count, arabicIndic(surahCount)),
                iconRes = R.drawable.ic_search,
                tag = HomeTestTags.QuickSurahs,
                onClick = onOpenSurahs,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(RafiqSpacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.md)) {
            QuickTile(
                label = if (savedPosition != null) {
                    stringResource(R.string.home_quick_continue)
                } else {
                    stringResource(R.string.home_quick_start)
                },
                supporting = if (savedPosition != null) {
                    stringResource(
                        R.string.home_continue_reference,
                        savedPosition.surahNameArabic,
                        arabicIndic(savedPosition.reference.ayah),
                    )
                } else {
                    stringResource(R.string.home_start_hint)
                },
                iconRes = R.drawable.ic_chevron_next,
                tag = HomeTestTags.QuickContinue,
                onClick = if (savedPosition != null) onContinue else onStart,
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
            .heightIn(min = 96.dp)
            .testTag(tag)
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(RafiqRadii.medium),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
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
            savedPosition = ResolvedPosition(QuranReference(2, 255), "البقرة"),
            mushafLastPage = 145,
            surahCount = 114,
            bookmarkCount = 3,
            themeMode = ThemeMode.SYSTEM,
            onContinueReading = {},
            onStartReading = {},
            onOpenSurahs = {},
            onOpenBookmarks = {},
            onOpenMushaf = {},
            onThemeModeChange = {},
        )
    }
}
