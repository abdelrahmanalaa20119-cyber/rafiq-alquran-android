package com.example.rafiqalquran.ui.quran.dhikr

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.dhikr.DailyJourney
import com.example.rafiqalquran.data.dhikr.DhikrActivity
import com.example.rafiqalquran.data.dhikr.DhikrEntry
import com.example.rafiqalquran.data.dhikr.DhikrReference
import com.example.rafiqalquran.data.reading.ReadingActivity
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.quran.arabicIndic
import com.example.rafiqalquran.ui.quran.rememberQuranFontFamily
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqReader
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing

/**
 * Home-only daily remembrance card.
 *
 * The count is a local personal tracking aid. The card never presents it as worship, Hasanat or
 * an automatic reward, and it only shows a progress bar when [DhikrActivity.targetCount] is not
 * null because the narration itself stated that number.
 */
@Composable
fun DailyDhikrCard(
    activity: DhikrActivity,
    onIncrement: () -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSourceDetails by rememberSaveable { mutableStateOf(false) }
    var showResetConfirmation by rememberSaveable { mutableStateOf(false) }
    val entry = activity.entry
    val countDescription = stringResource(
        R.string.home_dhikr_count_semantics,
        arabicIndic(activity.count),
    )

    Surface(
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.Dhikr),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
            DhikrHeader()
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Text(
                text = entry.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = rememberQuranFontFamily(),
                    fontSize = RafiqReader.quranTextSize,
                    lineHeight = RafiqReader.quranLineHeight,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Justify,
                modifier = Modifier.testTag(HomeTestTags.DhikrText),
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Text(
                text = stringResource(
                    R.string.home_dhikr_source,
                    entry.references.joinToString(" · ", transform = ::referenceLabel),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.testTag(HomeTestTags.DhikrSourceSummary),
            )
            Text(
                text = stringResource(R.string.home_dhikr_narrator, entry.narrator),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.md))

            if (!activity.isReadable) {
                Text(
                    text = stringResource(R.string.home_dhikr_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                DhikrCounter(
                    activity = activity,
                    countDescription = countDescription,
                    onIncrement = onIncrement,
                    onUndo = onUndo,
                    onReset = { showResetConfirmation = true },
                )
            }

            Spacer(modifier = Modifier.height(RafiqSpacing.xs))
            TextButton(
                onClick = { showSourceDetails = true },
                modifier = Modifier
                    .heightIn(min = RafiqSizes.minTouchTarget)
                    .testTag(HomeTestTags.DhikrSource),
            ) {
                Text(text = stringResource(R.string.home_dhikr_source_action))
            }
        }
    }

    if (showSourceDetails) {
        DhikrSourceDialog(entry = entry, onDismiss = { showSourceDetails = false })
    }
    if (showResetConfirmation) {
        ResetDhikrDialog(
            onDismiss = { showResetConfirmation = false },
            onConfirm = {
                showResetConfirmation = false
                onReset()
            },
        )
    }
}

@Composable
private fun DhikrHeader() {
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
            text = stringResource(R.string.home_dhikr_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DhikrCounter(
    activity: DhikrActivity,
    countDescription: String,
    onIncrement: () -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
) {
    val target = activity.targetCount
    val progress = activity.progress
    val animatedProgress by animateFloatAsState(
        targetValue = progress ?: 0f,
        label = "dhikr_progress",
    )

    Text(
        text = stringResource(R.string.home_dhikr_count, arabicIndic(activity.count)),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .testTag(HomeTestTags.DhikrCount)
            .semantics { contentDescription = countDescription },
    )
    if (target != null) {
        Text(
            text = stringResource(R.string.home_dhikr_target, arabicIndic(target)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(RafiqSpacing.sm))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(RafiqRadii.pill))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag(HomeTestTags.DhikrProgress)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = animatedProgress,
                        range = 0f..1f,
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.tertiary),
            )
        }
        Text(
            text = stringResource(
                R.string.home_dhikr_progress,
                arabicIndic(activity.count),
                arabicIndic(target),
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(top = RafiqSpacing.xs),
        )
        if (activity.isComplete) {
            Text(
                text = stringResource(R.string.home_dhikr_complete),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Text(
            text = stringResource(R.string.home_dhikr_no_target),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val undoDescription = stringResource(R.string.home_dhikr_undo_semantics)
    val incrementDescription = stringResource(R.string.home_dhikr_increment_semantics)
    Spacer(modifier = Modifier.height(RafiqSpacing.md))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.sm),
    ) {
        OutlinedButton(
            onClick = onUndo,
            enabled = activity.count > 0,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = RafiqSizes.minTouchTarget)
                .testTag(HomeTestTags.DhikrUndo)
                .semantics {
                    contentDescription = undoDescription
                },
        ) {
            Text(text = stringResource(R.string.home_dhikr_undo))
        }
        Button(
            onClick = onIncrement,
            enabled = target == null || !activity.isComplete,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = RafiqSizes.minTouchTarget)
                .testTag(HomeTestTags.DhikrIncrement)
                .semantics {
                    contentDescription = incrementDescription
                },
        ) {
            Text(text = stringResource(R.string.home_dhikr_increment))
        }
    }
    TextButton(
        onClick = onReset,
        modifier = Modifier
            .heightIn(min = RafiqSizes.minTouchTarget)
            .testTag(HomeTestTags.DhikrReset),
    ) {
        Text(text = stringResource(R.string.home_dhikr_reset))
    }
}

@Composable
private fun DhikrSourceDialog(entry: DhikrEntry, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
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
            ) {
                Text(
                    text = stringResource(R.string.home_dhikr_source_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.md))
                entry.references.forEach { reference ->
                    Text(
                        text = referenceLabel(reference),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(R.string.home_dhikr_narrator, entry.narrator),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.md))
                Text(
                    text = stringResource(R.string.home_dhikr_source_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                entry.sourceWordingNote?.let { note ->
                    Spacer(modifier = Modifier.height(RafiqSpacing.md))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(HomeTestTags.DhikrSourceWordingNote),
                    )
                }
                Spacer(modifier = Modifier.height(RafiqSpacing.lg))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RafiqSizes.minTouchTarget)
                        .testTag(HomeTestTags.DhikrSourceClose),
                ) {
                    Text(text = stringResource(R.string.home_dhikr_source_close))
                }
            }
        }
    }
}

@Composable
private fun ResetDhikrDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
                Text(
                    text = stringResource(R.string.home_dhikr_reset_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(R.string.home_dhikr_reset_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = RafiqSizes.minTouchTarget)
                            .testTag(HomeTestTags.DhikrResetCancel),
                    ) {
                        Text(text = stringResource(R.string.home_dhikr_reset_cancel))
                    }
                    Spacer(modifier = Modifier.width(RafiqSpacing.sm))
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .heightIn(min = RafiqSizes.minTouchTarget)
                            .testTag(HomeTestTags.DhikrResetConfirm),
                    ) {
                        Text(text = stringResource(R.string.home_dhikr_reset_confirm))
                    }
                }
            }
        }
    }
}

/**
 * A compact factual summary of today's reading and Dhikr activity.
 *
 * No values are inferred: page visits come from [ReadingActivity], Dhikr counts from
 * [DhikrActivity], and a target is shown only when the selected narration states one.
 */
@Composable
fun DailyJourneyCard(
    readingActivity: ReadingActivity,
    dhikrActivity: DhikrActivity?,
    modifier: Modifier = Modifier,
) {
    val journey = remember(readingActivity, dhikrActivity) {
        DailyJourney.from(readingActivity, dhikrActivity)
    }

    Surface(
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.Journey),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.xl)) {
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
                    text = stringResource(R.string.home_journey_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Text(
                text = stringResource(
                    R.string.home_journey_pages,
                    arabicIndic(journey.pagesVisited),
                    arabicIndic(journey.goalPages),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (journey.goalMet) {
                    stringResource(R.string.home_journey_goal_complete)
                } else {
                    stringResource(
                        R.string.home_journey_goal_remaining,
                        arabicIndic((journey.goalPages - journey.pagesVisited).coerceAtLeast(0)),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (journey.currentStreak == 0) {
                    stringResource(R.string.home_journey_no_streak)
                } else {
                    stringResource(
                        R.string.home_journey_streak,
                        arabicIndic(journey.currentStreak),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            when {
                dhikrActivity == null -> Text(
                    text = stringResource(R.string.home_journey_no_dhikr),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                !journey.dhikrReadable -> Text(
                    text = stringResource(R.string.home_journey_unreadable_dhikr),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                journey.dhikrTarget != null -> Text(
                    text = stringResource(
                        R.string.home_journey_dhikr_target,
                        arabicIndic(journey.dhikrCount ?: 0),
                        arabicIndic(journey.dhikrTarget),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                else -> Text(
                    text = stringResource(
                        R.string.home_journey_dhikr,
                        arabicIndic(journey.dhikrCount ?: 0),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Text(
                text = stringResource(R.string.home_journey_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun referenceLabel(reference: DhikrReference): String =
    "${reference.collection} ${arabicIndic(reference.hadithNumber)}"
