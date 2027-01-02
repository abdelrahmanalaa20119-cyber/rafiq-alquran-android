package com.example.rafiqalquran.ui.quran.hadith

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.hadith.HadithEntry
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing

/**
 * Home-only daily Hadith card.
 *
 * The narration is bundled and read-only. The card has no counter, target, reward, commentary or
 * network action; its only interaction is reading the exact source metadata.
 */
@Composable
fun DailyHadithCard(
    entry: HadithEntry,
    modifier: Modifier = Modifier,
) {
    var showSourceDetails by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(HomeTestTags.Hadith),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.30f),
        ),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
            HadithHeader()
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            Text(
                text = entry.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 22.sp,
                    lineHeight = 36.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Justify,
                modifier = Modifier.testTag(HomeTestTags.HadithText),
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.lg))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            Text(
                text = stringResource(R.string.home_hadith_narrator, entry.narrator),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(HomeTestTags.HadithNarrator),
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.xs))
            Text(
                text = stringResource(
                    R.string.home_hadith_source,
                    entry.collection,
                    arabicIndicReference(entry.reference),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.testTag(HomeTestTags.HadithSourceSummary),
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart,
            ) {
                TextButton(
                    onClick = { showSourceDetails = true },
                    modifier = Modifier
                        .heightIn(min = RafiqSizes.minTouchTarget)
                        .testTag(HomeTestTags.HadithSource),
                ) {
                    Text(text = stringResource(R.string.home_hadith_source_action))
                }
            }
        }
    }

    if (showSourceDetails) {
        HadithSourceDialog(
            entry = entry,
            onDismiss = { showSourceDetails = false },
        )
    }
}

@Composable
private fun HadithHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(24.dp)
                .background(MaterialTheme.colorScheme.tertiary)
                .clip(RoundedCornerShape(RafiqRadii.pill)),
        )
        Spacer(modifier = Modifier.width(RafiqSpacing.sm))
        Text(
            text = stringResource(R.string.home_hadith_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag(HomeTestTags.HadithTitle),
        )
    }
}

@Composable
private fun HadithSourceDialog(
    entry: HadithEntry,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.testTag(HomeTestTags.HadithSourceDialog),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = RafiqSizes.sheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(RafiqSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(RafiqSpacing.md),
            ) {
                Text(
                    text = stringResource(R.string.home_hadith_source_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 32.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Justify,
                )
                Text(
                    text = stringResource(R.string.home_hadith_collection, entry.collection),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(HomeTestTags.HadithSourceCollection),
                )
                Text(
                    text = stringResource(R.string.home_hadith_reference, entry.reference),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(HomeTestTags.HadithSourceReference),
                )
                Text(
                    text = stringResource(R.string.home_hadith_narrator, entry.narrator),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RafiqSizes.minTouchTarget)
                        .testTag(HomeTestTags.HadithSourceClose),
                ) {
                    Text(text = stringResource(R.string.home_hadith_source_close))
                }
            }
        }
    }
}

private fun arabicIndicReference(reference: String): String = buildString {
    reference.forEach { character ->
        if (character in '0'..'9') {
            append('\u0660' + (character - '0'))
        } else {
            append(character)
        }
    }
}
