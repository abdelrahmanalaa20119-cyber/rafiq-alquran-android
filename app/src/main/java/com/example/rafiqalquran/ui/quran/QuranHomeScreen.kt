package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.RevelationType
import com.example.rafiqalquran.data.quran.SurahInfo

/** A saved position that resolved to a real verse of the bundled edition. */
data class ResolvedPosition(
    val reference: QuranReference,
    val surahNameArabic: String,
)

/**
 * The Quran home: resume point, bookmark entry and the index of all 114 surahs.
 *
 * Nothing here invents content: every name, count and revelation type comes from [surahs], which
 * the caller reads from the canonical metadata.
 */
@Composable
fun QuranHomeScreen(
    surahs: List<SurahInfo>,
    savedPosition: ResolvedPosition?,
    onContinueReading: (QuranReference) -> Unit,
    onOpenSurah: (Int) -> Unit,
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMushaf: () -> Unit = {},
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val visibleSurahs = remember(surahs, filter) { filterSurahs(surahs, filter) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))

            if (savedPosition != null) {
                ContinueReadingCard(
                    savedPosition = savedPosition,
                    onContinue = { onContinueReading(savedPosition.reference) },
                )
            } else {
                Button(
                    onClick = { onOpenSurah(1) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.home_start_from_fatiha))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onOpenMushaf, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.home_open_mushaf))
            }

            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onOpenBookmarks, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.home_bookmarks))
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(text = stringResource(R.string.home_filter_hint)) },
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

        if (visibleSurahs.isEmpty()) {
            Text(
                text = stringResource(R.string.home_filter_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items = visibleSurahs, key = { it.index }) { surah ->
                    SurahRow(surah = surah, onClick = { onOpenSurah(surah.index) })
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    savedPosition: ResolvedPosition,
    onContinue: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Spacer(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.secondary),
            )
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.home_continue_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = savedPosition.surahNameArabic,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.home_continue_ayah,
                        arabicIndic(savedPosition.reference.ayah),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onContinue) {
                    Text(text = stringResource(R.string.home_continue_action))
                }
            }
        }
    }
}

@Composable
private fun SurahRow(surah: SurahInfo, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = arabicIndic(surah.index),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.width(36.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = surah.nameArabic,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.home_surah_meta,
                    stringResource(
                        if (surah.revelationType == RevelationType.MECCAN) {
                            R.string.revelation_meccan
                        } else {
                            R.string.revelation_medinan
                        },
                    ),
                    arabicIndic(surah.ayahCount),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
    }
    HorizontalDivider(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

/**
 * Local, case-insensitive filter over the canonical metadata: Arabic name, transliteration, English
 * name and surah number. No network and no derived data.
 */
internal fun filterSurahs(surahs: List<SurahInfo>, query: String): List<SurahInfo> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return surahs
    // Digits are folded for the numeric comparison only, so "2", "٢" and "۲" all find surah 2
    // while the displayed names stay exactly as the canonical metadata has them.
    val numericQuery = normalizeDigits(trimmed)
    return surahs.filter { surah ->
        surah.nameArabic.contains(trimmed) ||
            surah.nameTransliteration.contains(trimmed, ignoreCase = true) ||
            surah.nameEnglish.contains(trimmed, ignoreCase = true) ||
            surah.index.toString() == numericQuery
    }
}
