package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.QuranNavigator
import com.example.rafiqalquran.data.quran.QuranReference

/**
 * The Go To interface: a surah with an ayah inside it, a juz, a hizb or a quarter.
 *
 * Every target is resolved through [QuranNavigator] and shown with the verse it starts at, so the
 * user sees where they are going before they go. Nothing here addresses the Tanzil page metadata:
 * those pages are not the printed 1441 edition and are not offered as navigation.
 */
@Composable
fun GoToDialog(
    navigator: QuranNavigator,
    initialSurah: Int,
    onDismiss: () -> Unit,
    onNavigate: (QuranReference) -> Unit,
) {
    var state by rememberSaveable(stateSaver = GoToState.Saver) {
        mutableStateOf(GoToState().withSurah(navigator, initialSurah))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Text(
                    text = stringResource(R.string.goto_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                GoToSection(title = stringResource(R.string.goto_surah_section)) {
                    Stepper(
                        label = stringResource(R.string.goto_surah_label),
                        value = state.surah,
                        max = navigator.surahCount,
                        detail = navigator.surahName(state.surah).orEmpty(),
                        onValue = { state = state.withSurah(navigator, it) },
                    )
                    Stepper(
                        label = stringResource(R.string.goto_ayah_label),
                        value = state.ayah,
                        max = navigator.ayahCountOf(state.surah) ?: 1,
                        detail = null,
                        onValue = { state = state.withAyah(navigator, it) },
                    )
                    GoToAction {
                        state.surahReference(navigator)?.let(onNavigate)
                    }
                }

                GoToSection(title = stringResource(R.string.goto_juz_section)) {
                    Stepper(
                        label = stringResource(R.string.goto_juz_label),
                        value = state.juz,
                        max = navigator.juzCount,
                        detail = referenceLabel(navigator, state.juzReference(navigator)),
                        onValue = { state = state.withJuz(navigator, it) },
                    )
                    GoToAction {
                        state.juzReference(navigator)?.let(onNavigate)
                    }
                }

                if (navigator.hizbCount > 0) {
                    GoToSection(title = stringResource(R.string.goto_hizb_section)) {
                        Stepper(
                            label = stringResource(R.string.goto_hizb_label),
                            value = state.hizb,
                            max = navigator.hizbCount,
                            detail = referenceLabel(navigator, state.hizbReference(navigator)),
                            onValue = { state = state.withHizb(navigator, it) },
                        )
                        GoToAction {
                            state.hizbReference(navigator)?.let(onNavigate)
                        }
                    }
                }

                GoToSection(title = stringResource(R.string.goto_quarter_section)) {
                    Stepper(
                        label = stringResource(R.string.goto_quarter_label),
                        value = state.quarter,
                        max = navigator.quarterCount,
                        detail = referenceLabel(navigator, state.quarterReference(navigator)),
                        onValue = { state = state.withQuarter(navigator, it) },
                    )
                    GoToAction {
                        state.quarterReference(navigator)?.let(onNavigate)
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.goto_close))
                }
            }
        }
    }
}

@Composable
private fun GoToSection(title: String, content: @Composable () -> Unit) {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(modifier = Modifier.height(8.dp))
    content()
}

@Composable
private fun GoToAction(onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text = stringResource(R.string.goto_action))
    }
}

/**
 * A value with decrement/increment controls.
 *
 * The buttons carry the field name in their content description, so a screen reader announces
 * "increase, juz number" rather than an unlabelled chevron.
 */
@Composable
internal fun Stepper(
    label: String,
    value: Int,
    max: Int,
    detail: String?,
    onValue: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onValue(value - 1) }, enabled = value > 1) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_previous),
                    contentDescription = stringResource(R.string.goto_decrease, label),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = arabicIndic(value),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 40.dp),
            )
            IconButton(onClick = { onValue(value + 1) }, enabled = value < max) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_next),
                    contentDescription = stringResource(R.string.goto_increase, label),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "البقرة · الآية ١٤٢", the verse a section currently points at. */
@Composable
private fun referenceLabel(navigator: QuranNavigator, reference: QuranReference?): String? =
    reference?.let {
        stringResource(
            R.string.goto_reference,
            navigator.surahNameOf(it).orEmpty(),
            arabicIndic(it.ayah),
        )
    }
