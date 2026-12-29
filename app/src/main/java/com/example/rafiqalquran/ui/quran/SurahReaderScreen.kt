package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.QuranAyah
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.RevelationType
import com.example.rafiqalquran.data.quran.SurahInfo
import com.example.rafiqalquran.data.quran.SurahOpening
import com.example.rafiqalquran.ui.theme.RafiqElevations
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqReader
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long the list must stay still before the position is considered the user's reading point. */
private const val POSITION_SETTLE_MILLIS = 600L

/**
 * Continuous vertical reading of one surah, one ayah per item.
 *
 * Positions are always [QuranReference] values, so a second reading mode can be added later without
 * touching what is stored. The Tanzil page metadata is deliberately not used here: it does not
 * describe the printed 1441 edition, and no verified page map exists yet.
 *
 * The previous/next controls move between surahs and are disabled at the ends of the mushaf, so the
 * reader can cross the whole Quran without returning to the index.
 */
@Composable
fun SurahReaderScreen(
    surah: SurahInfo,
    ayahs: List<QuranAyah>,
    opening: SurahOpening,
    initialTarget: QuranReference?,
    bookmarked: Set<QuranReference>,
    previousSurah: Int?,
    nextSurah: Int?,
    onBack: () -> Unit,
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit,
    onOpenGoTo: () -> Unit,
    onToggleBookmark: (QuranReference) -> Unit,
    onPositionChanged: (QuranReference) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    val targetKey = initialTarget?.let { "${it.surah}:${it.ayah}" }
    // The surah is part of the key, so moving to another surah scrolls to its top while a
    // configuration change restores the list position instead of re-applying the target.
    val applyKey = "${surah.index}:${targetKey ?: "top"}"
    // Survives a configuration change, so rotating does not yank the reader back to the target.
    var appliedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var trackingPosition by remember { mutableStateOf(false) }

    LaunchedEffect(applyKey, ayahs.size) {
        if (ayahs.isEmpty()) return@LaunchedEffect
        if (appliedKey == applyKey) {
            trackingPosition = true
            return@LaunchedEffect
        }
        appliedKey = applyKey
        val targetIndex = initialTarget?.let { reference ->
            ayahs.indexOfFirst { it.reference == reference }
        } ?: -1
        // The first item is the surah header, so an ayah sits at index + 1.
        listState.scrollToItem(if (targetIndex > 0) targetIndex + 1 else 0)
        // Saving starts only after the restore scroll, so a bookmark jump never records the
        // surah's first ayah on its way past.
        trackingPosition = true
    }

    var lastSaved by remember(surah.index) { mutableStateOf<QuranReference?>(null) }

    LaunchedEffect(ayahs.size, trackingPosition) {
        if (!trackingPosition || ayahs.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }.collectLatest { itemIndex ->
            val ayahIndex = (itemIndex - 1).coerceIn(0, ayahs.lastIndex)
            val reference = ayahs[ayahIndex].reference
            // collectLatest cancels this delay whenever the list keeps moving, so the database is
            // written once the scroll settles rather than on every frame.
            delay(POSITION_SETTLE_MILLIS)
            if (reference != lastSaved) {
                lastSaved = reference
                onPositionChanged(reference)
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            ReaderTopBar(
                surah = surah,
                previousSurah = previousSurah,
                nextSurah = nextSurah,
                onBack = onBack,
                onPreviousSurah = onPreviousSurah,
                onNextSurah = onNextSurah,
                onOpenGoTo = onOpenGoTo,
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = RafiqReader.contentMaxWidth)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(
                    start = RafiqReader.sidePadding,
                    end = RafiqReader.sidePadding,
                    bottom = RafiqReader.bottomPadding,
                ),
            ) {
                item(key = "surah-header") {
                    SurahHeader(surah = surah, opening = opening)
                }
                items(items = ayahs, key = { "${it.surah}:${it.ayah}" }) { ayah ->
                    AyahItem(
                        ayah = ayah,
                        isBookmarked = ayah.reference in bookmarked,
                        onToggleBookmark = { onToggleBookmark(ayah.reference) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    surah: SurahInfo,
    previousSurah: Int?,
    nextSurah: Int?,
    onBack: () -> Unit,
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit,
    onOpenGoTo: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = RafiqElevations.bar,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.reader_back),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                // Chevrons are auto-mirrored, so "previous" points to the start of the book in RTL.
                IconButton(onClick = onPreviousSurah, enabled = previousSurah != null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_previous),
                        contentDescription = stringResource(R.string.reader_previous_surah),
                    )
                }
                IconButton(onClick = onNextSurah, enabled = nextSurah != null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_next),
                        contentDescription = stringResource(R.string.reader_next_surah),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = surah.nameArabic,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.reader_position_summary,
                            arabicIndic(surah.index),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                TextButton(onClick = onOpenGoTo) {
                    Text(text = stringResource(R.string.reader_go_to))
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
            )
        }
    }
}

@Composable
private fun SurahHeader(surah: SurahInfo, opening: SurahOpening) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = RafiqSpacing.xxl, bottom = RafiqSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = surah.nameArabic,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(RafiqSpacing.sm))
        Box(
            modifier = Modifier
                .width(RafiqSizes.heroAccentWidth)
                .height(RafiqSizes.heroAccentHeight)
                .background(MaterialTheme.colorScheme.tertiary)
                .clip(RoundedCornerShape(RafiqRadii.pill)),
        )
        Spacer(modifier = Modifier.height(RafiqSpacing.sm))
        Text(
            text = stringResource(
                R.string.reader_surah_meta,
                stringResource(
                    if (surah.revelationType == RevelationType.MECCAN) {
                        R.string.revelation_meccan
                    } else {
                        R.string.revelation_medinan
                    },
                ),
                arabicIndic(surah.ayahCount),
                arabicIndic(surah.revelationOrder),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (opening is SurahOpening.Basmala) {
            Spacer(modifier = Modifier.height(RafiqSpacing.xl))
            Text(
                text = opening.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = rememberQuranFontFamily(),
                    fontSize = RafiqReader.basmalaTextSize,
                    lineHeight = RafiqReader.basmalaLineHeight,
                ),
                color = MaterialTheme.colorScheme.tertiary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(RafiqSpacing.lg))
    }
}

@Composable
private fun AyahItem(
    ayah: QuranAyah,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = RafiqReader.ayahVerticalPadding),
    ) {
        Text(
            text = ayah.text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = rememberQuranFontFamily(),
                fontSize = RafiqReader.quranTextSize,
                lineHeight = RafiqReader.quranLineHeight,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Justify,
        )
        Spacer(modifier = Modifier.height(RafiqReader.ayahControlSpacing))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                ),
            ) {
                Text(
                    text = arabicIndic(ayah.ayah),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .sizeIn(
                            minWidth = RafiqSizes.verseBadgeMinSize,
                            minHeight = RafiqSizes.verseBadgeMinSize,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.width(RafiqReader.ayahControlSpacing))
            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.size(RafiqSizes.minTouchTarget),
            ) {
                Icon(
                    painter = painterResource(
                        if (isBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_outline,
                    ),
                    contentDescription = stringResource(
                        if (isBookmarked) R.string.ayah_bookmark_remove else R.string.ayah_bookmark_add,
                    ),
                    tint = if (isBookmarked) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}
