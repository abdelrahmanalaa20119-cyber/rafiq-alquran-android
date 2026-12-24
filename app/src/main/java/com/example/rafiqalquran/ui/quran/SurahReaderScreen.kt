package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.QuranAyah
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.RevelationType
import com.example.rafiqalquran.data.quran.SurahInfo
import com.example.rafiqalquran.data.quran.SurahOpening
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
 */
@Composable
fun SurahReaderScreen(
    surah: SurahInfo,
    ayahs: List<QuranAyah>,
    opening: SurahOpening,
    initialTarget: QuranReference?,
    bookmarked: Set<QuranReference>,
    onBack: () -> Unit,
    onToggleBookmark: (QuranReference) -> Unit,
    onPositionChanged: (QuranReference) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    val targetKey = initialTarget?.let { "${it.surah}:${it.ayah}" }
    // Survives a configuration change, so rotating does not yank the reader back to the target.
    var appliedTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var trackingPosition by remember { mutableStateOf(false) }

    LaunchedEffect(targetKey, ayahs.size) {
        if (ayahs.isEmpty()) return@LaunchedEffect
        if (appliedTarget == targetKey) {
            trackingPosition = true
            return@LaunchedEffect
        }
        appliedTarget = targetKey
        val targetIndex = initialTarget?.let { reference ->
            ayahs.indexOfFirst { it.reference == reference }
        } ?: -1
        // The first item is the surah header, so an ayah sits at index + 1.
        if (targetIndex > 0) listState.scrollToItem(targetIndex + 1)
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

    Column(modifier = modifier.fillMaxSize()) {
        ReaderTopBar(surah = surah, onBack = onBack)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 48.dp),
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

@Composable
private fun ReaderTopBar(surah: SurahInfo, onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = surah.nameArabic,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.reader_position_summary, arabicIndic(surah.index)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SurahHeader(surah: SurahInfo, opening: SurahOpening) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = surah.nameArabic,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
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
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = opening.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = rememberQuranFontFamily(),
                    fontSize = 26.sp,
                    lineHeight = 52.sp,
                ),
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AyahItem(
    ayah: QuranAyah,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            text = ayah.text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = rememberQuranFontFamily(),
                fontSize = 27.sp,
                lineHeight = 54.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Justify,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = arabicIndic(ayah.ayah),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onToggleBookmark, modifier = Modifier.size(40.dp)) {
                Icon(
                    painter = painterResource(
                        if (isBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_outline,
                    ),
                    contentDescription = stringResource(
                        if (isBookmarked) R.string.ayah_bookmark_remove else R.string.ayah_bookmark_add,
                    ),
                    tint = if (isBookmarked) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}
