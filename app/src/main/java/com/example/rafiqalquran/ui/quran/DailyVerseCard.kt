package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.DailyVerse
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqReader
import com.example.rafiqalquran.ui.theme.RafiqSpacing

/** A verified, locally selected verse. Unavailable content is explained, never invented. */
@Composable
fun DailyVerseCard(
    verse: DailyVerse?,
    onOpenVerse: (com.example.rafiqalquran.data.quran.QuranReference) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.DailyVerse),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
            Text(
                text = stringResource(R.string.home_daily_verse_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            if (verse == null) {
                Text(
                    text = stringResource(
                        R.string.home_daily_verse_unavailable,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = verse.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = rememberQuranFontFamily(),
                        fontSize = RafiqReader.quranTextSize,
                        lineHeight = RafiqReader.quranLineHeight,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Justify,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(
                        R.string.home_daily_verse_reference,
                        verse.surahNameArabic,
                        arabicIndic(verse.reference.ayah),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.xs))
                TextButton(
                    onClick = { onOpenVerse(verse.reference) },
                    modifier = Modifier.testTag(HomeTestTags.DailyVerseOpen),
                ) {
                    Text(text = stringResource(R.string.home_daily_verse_open))
                }
            }
        }
    }
}
