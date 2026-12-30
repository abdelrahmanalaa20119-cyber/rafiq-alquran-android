package com.example.rafiqalquran.ui.quran.prayer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.prayer.PrayerCalculationMethod
import com.example.rafiqalquran.data.prayer.PrayerLocationKind
import com.example.rafiqalquran.data.prayer.PrayerSchedule
import com.example.rafiqalquran.data.prayer.PrayerTime
import com.example.rafiqalquran.data.prayer.PrayerUiStatus
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.quran.arabicIndic
import com.example.rafiqalquran.ui.theme.RafiqRadii
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing
import java.time.ZoneId

/** The prayer card and its compact settings sheet, both scoped to Home. */
@Composable
fun PrayerSummaryCard(
    state: PrayerHomeState,
    modifier: Modifier = Modifier,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val ui = state.ui
    val schedule = ui.schedule
    val zone = schedule?.let {
        runCatching { ZoneId.of(it.timeZoneId) }.getOrDefault(ZoneId.systemDefault())
    } ?: ZoneId.systemDefault()

    Surface(
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.Prayer),
        shape = RoundedCornerShape(RafiqRadii.large),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.lg)) {
            PrayerHeader(
                state = state,
                onRefresh = state.onRefresh,
                onOpenSettings = { showSettings = true },
            )

            if (ui.status == PrayerUiStatus.LOADING && schedule == null) {
                PrayerLoading()
            } else if (schedule == null) {
                PrayerUnavailable(
                    status = ui.status,
                    onOpenSettings = { showSettings = true },
                    onActivateLocation = state.onActivateLocation,
                )
            } else {
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = formatPrayerDate(schedule.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.home_prayer_method_label,
                        methodLabel(schedule.method),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (ui.locationKind == PrayerLocationKind.DEFAULT) {
                    Text(
                        text = stringResource(R.string.home_prayer_default_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                PrayerStatusBanner(
                    status = ui.status,
                    onOpenSettings = { showSettings = true },
                )

                if (ui.nextPrayer != null) {
                    Spacer(modifier = Modifier.height(RafiqSpacing.md))
                    NextPrayerPanel(
                        nextPrayer = ui.nextPrayer,
                        nowMillis = state.nowMillis,
                        zoneId = zone,
                    )
                }

                Spacer(modifier = Modifier.height(RafiqSpacing.md))
                PrayerTimesGrid(schedule = schedule, zoneId = zone)
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                Text(
                    text = stringResource(R.string.home_prayer_local_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.xs))
                Text(
                    text = stringResource(R.string.home_prayer_mosque_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = state.onActivateLocation,
                        modifier = Modifier.testTag(HomeTestTags.PrayerActivate),
                    ) {
                        Text(
                            text = if (ui.locationKind == PrayerLocationKind.DEVICE) {
                                stringResource(R.string.home_prayer_refresh_location)
                            } else {
                                stringResource(R.string.home_prayer_use_location)
                            },
                        )
                    }
                    TextButton(
                        onClick = { showSettings = true },
                        modifier = Modifier.testTag(HomeTestTags.PrayerSettings),
                    ) {
                        Text(text = stringResource(R.string.home_prayer_settings))
                    }
                }
            }
        }
    }

    if (showSettings) {
        PrayerSettingsSheet(state = state, onDismiss = { showSettings = false })
    }
}

@Composable
private fun PrayerHeader(
    state: PrayerHomeState,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)),
            modifier = Modifier.size(RafiqSizes.quickIcon),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_prayer),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(10.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = RafiqSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.home_prayer_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = locationLabel(state),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag(HomeTestTags.PrayerRefresh),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh),
                contentDescription = stringResource(R.string.home_prayer_refresh),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag(HomeTestTags.PrayerSettingsIcon),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tools),
                contentDescription = stringResource(R.string.home_prayer_settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PrayerLoading() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = RafiqSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(modifier = Modifier.width(RafiqSpacing.sm))
        Text(
            text = stringResource(R.string.home_prayer_loading),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrayerUnavailable(
    status: PrayerUiStatus,
    onOpenSettings: () -> Unit,
    onActivateLocation: () -> Unit,
) {
    val message = when (status) {
        PrayerUiStatus.REQUESTING -> stringResource(R.string.home_prayer_requesting)
        PrayerUiStatus.PERMISSION_DENIED -> stringResource(R.string.home_prayer_permission_denied)
        PrayerUiStatus.SERVICES_DISABLED -> stringResource(R.string.home_prayer_services_disabled)
        PrayerUiStatus.NO_RESULT -> stringResource(R.string.home_prayer_no_result)
        else -> stringResource(R.string.home_prayer_error)
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = RafiqSpacing.md),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(RafiqSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.sm)) {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag(HomeTestTags.PrayerSettings),
            ) {
                Text(text = stringResource(R.string.home_prayer_choose_city))
            }
            TextButton(onClick = onActivateLocation) {
                Text(text = stringResource(R.string.home_prayer_use_location))
            }
        }
    }
}

@Composable
private fun PrayerStatusBanner(
    status: PrayerUiStatus,
    onOpenSettings: () -> Unit,
) {
    val message = when (status) {
        PrayerUiStatus.REQUESTING -> stringResource(R.string.home_prayer_requesting)
        PrayerUiStatus.PERMISSION_DENIED -> stringResource(R.string.home_prayer_permission_denied)
        PrayerUiStatus.SERVICES_DISABLED -> stringResource(R.string.home_prayer_services_disabled)
        PrayerUiStatus.NO_RESULT -> stringResource(R.string.home_prayer_no_result)
        PrayerUiStatus.ERROR -> stringResource(R.string.home_prayer_error)
        else -> null
    } ?: return

    if (status == PrayerUiStatus.REQUESTING) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = RafiqSpacing.sm))
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = RafiqSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (status != PrayerUiStatus.REQUESTING) {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag(HomeTestTags.PrayerManual),
            ) {
                Text(text = stringResource(R.string.home_prayer_choose_city))
            }
        }
    }
}

@Composable
private fun NextPrayerPanel(
    nextPrayer: com.example.rafiqalquran.data.prayer.NextPrayer,
    nowMillis: Long,
    zoneId: ZoneId,
) {
    val remaining = remainingTime(nowMillis, nextPrayer.epochMillis)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RafiqRadii.medium),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(RafiqSpacing.md)) {
            Text(
                text = stringResource(R.string.home_prayer_next),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = prayerName(nextPrayer.prayer),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatPrayerTime(nextPrayer.epochMillis, zoneId),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = if (remaining.isNow) {
                    stringResource(R.string.home_prayer_now)
                } else if (remaining.hours > 0) {
                    stringResource(
                        R.string.home_prayer_remaining_hours,
                        arabicIndic(remaining.hours),
                        arabicIndic(remaining.minutes),
                    )
                } else {
                    stringResource(
                        R.string.home_prayer_remaining_minutes,
                        arabicIndic(remaining.minutes),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                modifier = Modifier.testTag(HomeTestTags.PrayerCountdown),
            )
        }
    }
}

@Composable
private fun PrayerTimesGrid(schedule: PrayerSchedule, zoneId: ZoneId) {
    val firstRow = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR)
    val secondRow = listOf(PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA)
    Column(verticalArrangement = Arrangement.spacedBy(RafiqSpacing.sm)) {
        PrayerTimeRow(firstRow, schedule, zoneId)
        PrayerTimeRow(secondRow, schedule, zoneId)
    }
}

@Composable
private fun PrayerTimeRow(
    prayers: List<PrayerTime>,
    schedule: PrayerSchedule,
    zoneId: ZoneId,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        prayers.forEach { prayer ->
            PrayerTimeCell(
                prayer = prayer,
                epochMillis = schedule.timeOf(prayer),
                zoneId = zoneId,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PrayerTimeCell(
    prayer: PrayerTime,
    epochMillis: Long,
    zoneId: ZoneId,
    modifier: Modifier = Modifier,
) {
    val isSunrise = prayer == PrayerTime.SUNRISE
    Column(
        modifier = modifier
            .padding(horizontal = RafiqSpacing.xxs)
            .testTag(
                if (isSunrise) HomeTestTags.PrayerSunrise else HomeTestTags.PrayerTimePrefix + prayer.name,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = prayerName(prayer),
            style = MaterialTheme.typography.labelSmall,
            color = if (isSunrise) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = formatPrayerTime(epochMillis, zoneId),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSunrise) FontWeight.Normal else FontWeight.SemiBold,
            color = if (isSunrise) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        if (isSunrise) {
            Text(
                text = stringResource(R.string.home_prayer_not_obligatory),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun locationLabel(state: PrayerHomeState): String = when (state.ui.locationKind) {
    PrayerLocationKind.DEVICE -> stringResource(R.string.home_prayer_location_device)
    PrayerLocationKind.MANUAL -> stringResource(
        R.string.home_prayer_location_manual,
        state.ui.locationLabel,
    )

    PrayerLocationKind.DEFAULT -> stringResource(
        R.string.home_prayer_location_default,
        state.ui.locationLabel,
    )
}

@Composable
private fun prayerName(prayer: PrayerTime): String = stringResource(
    when (prayer) {
        PrayerTime.FAJR -> R.string.home_prayer_fajr
        PrayerTime.SUNRISE -> R.string.home_prayer_sunrise
        PrayerTime.DHUHR -> R.string.home_prayer_dhuhr
        PrayerTime.ASR -> R.string.home_prayer_asr
        PrayerTime.MAGHRIB -> R.string.home_prayer_maghrib
        PrayerTime.ISHA -> R.string.home_prayer_isha
    },
)

@Composable
internal fun methodLabel(method: PrayerCalculationMethod): String = stringResource(
    when (method) {
        PrayerCalculationMethod.EGYPTIAN -> R.string.home_prayer_method_egyptian
        PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE -> R.string.home_prayer_method_mwl
        PrayerCalculationMethod.UMM_AL_QURA -> R.string.home_prayer_method_umm_al_qura
        PrayerCalculationMethod.KARACHI -> R.string.home_prayer_method_karachi
    },
)
