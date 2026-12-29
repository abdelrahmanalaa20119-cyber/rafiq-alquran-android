package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.RevelationType
import com.example.rafiqalquran.data.quran.SurahInfo
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing

object QuranIndexTestTags {
    const val Root = "quran_index_root"
    const val Search = "quran_index_search"
    const val RowPrefix = "quran_index_surah_"
}

/**
 * The dedicated Quran tab: the complete canonical surah list plus the existing local search.
 *
 * This is the same 114-entry metadata list the reader uses; no second index or reader stack is
 * introduced. Search matches Arabic name, transliteration, English name and folded digits.
 */
@Composable
fun QuranIndexScreen(
    surahs: List<SurahInfo>,
    onOpenSurah: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val visibleSurahs = remember(surahs, filter) { filterSurahs(surahs, filter) }

    Box(modifier = modifier.fillMaxSize().testTag(QuranIndexTestTags.Root)) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .widthIn(max = RafiqSizes.contentMaxWidth)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = RafiqSpacing.page,
                        end = RafiqSpacing.page,
                        top = RafiqSpacing.lg,
                        bottom = RafiqSpacing.md,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.quran_index_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.xs))
                Text(
                    text = stringResource(
                        R.string.quran_index_subtitle,
                        arabicIndic(surahs.size),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.md))
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    modifier = Modifier.fillMaxWidth().testTag(QuranIndexTestTags.Search),
                    singleLine = true,
                    shape = RoundedCornerShape(RafiqRadii.medium),
                    label = { Text(text = stringResource(R.string.home_filter_hint)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            if (visibleSurahs.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_filter_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(RafiqSpacing.page),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = visibleSurahs, key = { it.index }) { surah ->
                        SurahRow(surah = surah, onClick = { onOpenSurah(surah.index) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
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
            .heightIn(min = 64.dp)
            .testTag("${QuranIndexTestTags.RowPrefix}${surah.index}")
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = RafiqSpacing.page, vertical = RafiqSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = arabicIndic(surah.index),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.width(RafiqSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = surah.nameArabic,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
        Icon(
            painter = painterResource(R.drawable.ic_chevron_next),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
        )
    }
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
