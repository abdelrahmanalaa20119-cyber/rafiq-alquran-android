package com.example.rafiqalquran.ui.quran.prayer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.prayer.AsrMadhab
import com.example.rafiqalquran.data.prayer.PrayerCalculationMethod
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PrayerSettingsSheet(
    state: PrayerHomeState,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = RafiqSizes.sheetMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(start = RafiqSpacing.page, end = RafiqSpacing.page, bottom = RafiqSpacing.xxl),
        ) {
            Text(
                text = stringResource(R.string.home_prayer_settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.xs))
            Text(
                text = stringResource(R.string.home_prayer_settings_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            OutlinedButton(
                onClick = state.onActivateLocation,
                modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.PrayerSheetLocation),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_location),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(RafiqSpacing.sm))
                Text(text = stringResource(R.string.home_prayer_use_location))
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            Text(
                text = stringResource(R.string.home_prayer_city_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            state.cities.forEach { city ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RafiqSizes.minTouchTarget)
                        .clickable(role = Role.RadioButton) {
                            state.onSelectCity(city.id)
                            onDismiss()
                        }
                        .padding(vertical = RafiqSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = city.nameArabic,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.preferences.cityId == city.id && state.preferences.cityChosen) {
                        Text(
                            text = stringResource(R.string.home_prayer_selected),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            Text(
                text = stringResource(R.string.home_prayer_method_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Column(verticalArrangement = Arrangement.spacedBy(RafiqSpacing.sm)) {
                PrayerCalculationMethod.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.sm)) {
                        row.forEach { method ->
                            FilterChip(
                                selected = state.preferences.method == method,
                                onClick = { state.onSelectMethod(method) },
                                label = {
                                    Text(
                                        text = methodLabel(method),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            Text(
                text = stringResource(R.string.home_prayer_madhab_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(RafiqSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(RafiqSpacing.sm)) {
                AsrMadhab.entries.forEach { madhab ->
                    FilterChip(
                        selected = state.preferences.madhab == madhab,
                        onClick = { state.onSelectMadhab(madhab) },
                        label = {
                            Text(
                                text = stringResource(
                                    when (madhab) {
                                        AsrMadhab.SHAFI -> R.string.home_prayer_madhab_shafi
                                        AsrMadhab.HANAFI -> R.string.home_prayer_madhab_hanafi
                                    },
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(RafiqSpacing.md))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.PrayerSheetClose),
            ) {
                Text(text = stringResource(R.string.home_prayer_close))
            }
        }
    }
}
