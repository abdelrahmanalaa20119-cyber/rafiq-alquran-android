package com.example.rafiqalquran.ui.quran.mushaf

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.quran.MushafNavigation
import com.example.rafiqalquran.data.quran.MushafNavigationTarget
import com.example.rafiqalquran.ui.quran.GoToState
import com.example.rafiqalquran.ui.quran.Stepper
import com.example.rafiqalquran.ui.quran.arabicIndic
import com.example.rafiqalquran.ui.theme.RafiqSizes
import com.example.rafiqalquran.ui.theme.RafiqSpacing

/** Stable tags for the instrumentation tests; they carry no behaviour. */
internal object MushafNavigationTags {
    const val PAGE_INPUT = "mushaf_page_input"
    const val CONFIRM = "mushaf_nav_go"
    const val CONTENT = "mushaf_nav_content"
    const val CLOSE = "mushaf_nav_close"
}

private enum class NavigationTab(val label: Int) {
    Page(R.string.mushaf_nav_page),
    Surah(R.string.mushaf_nav_surah),
    Juz(R.string.mushaf_nav_juz),
    Hizb(R.string.mushaf_nav_hizb),
}

/**
 * One compact entry point for every Mushaf destination: printed page, surah + ayah, juz or hizb.
 *
 * The four choices live in tabs instead of four permanent toolbar buttons, so the sheet stays
 * readable on a narrow screen. Surah, ayah, juz and hizb are clamped by [GoToState] and resolved to
 * a printed page through [MushafNavigation]; the resolved page is shown before navigating, and the
 * action is disabled when the edition has no such target.
 *
 * The sheet is capped to the available height and scrolls internally, including its close action.
 * Safe-drawing and IME padding keep every control reachable around system bars, cutouts and the
 * keyboard; the tab strip scrolls so large font scales do not clip a destination.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MushafNavigationSheet(
    navigation: MushafNavigation,
    initialPage: Int,
    onDismiss: () -> Unit,
    onNavigateToPage: (Int) -> Unit,
) {
    val navigator = navigation.navigator
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pageText by rememberSaveable { mutableStateOf("") }
    var state by rememberSaveable(stateSaver = GoToState.Saver) {
        mutableStateOf(GoToState().withSurah(navigator, navigation.surahOf(initialPage) ?: 1))
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxContentHeight = if (maxHeight.value.isFinite()) {
                maxHeight * 0.92f
            } else {
                RafiqSizes.sheetMaxHeight
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxContentHeight)
                    .imePadding()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .testTag(MushafNavigationTags.CONTENT)
                    .padding(horizontal = RafiqSpacing.lg, vertical = RafiqSpacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.mushaf_nav_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(RafiqSpacing.sm))
                PrimaryScrollableTabRow(
                    selectedTabIndex = tab,
                    edgePadding = RafiqSpacing.lg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NavigationTab.entries.forEachIndexed { index, entry ->
                        Tab(
                            selected = tab == index,
                            onClick = { tab = index },
                            text = { Text(text = stringResource(entry.label)) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(RafiqSpacing.md))

                when (NavigationTab.entries[tab]) {
                    NavigationTab.Page -> PageSection(
                        text = pageText,
                        onTextChange = { pageText = MushafPageNumber.sanitizeInput(it) },
                        onNavigate = onNavigateToPage,
                    )

                    NavigationTab.Surah -> {
                        Stepper(
                            label = stringResource(R.string.goto_surah_label),
                            value = state.surah,
                            max = navigation.surahCount,
                            detail = navigation.surahName(state.surah).orEmpty(),
                            onValue = { state = state.withSurah(navigator, it) },
                        )
                        Stepper(
                            label = stringResource(R.string.goto_ayah_label),
                            value = state.ayah,
                            max = navigation.ayahCountOf(state.surah) ?: 1,
                            detail = null,
                            onValue = { state = state.withAyah(navigator, it) },
                        )
                        val target = navigation.surahAyahTarget(state.surah, state.ayah)
                        TargetSummary(target = target, navigation = navigation)
                        NavigateButton(target = target, onNavigateToPage = onNavigateToPage)
                    }

                    NavigationTab.Juz -> {
                        Stepper(
                            label = stringResource(R.string.goto_juz_label),
                            value = state.juz,
                            max = navigation.juzCount,
                            detail = null,
                            onValue = { state = state.withJuz(navigator, it) },
                        )
                        val target = navigation.juzTarget(state.juz)
                        TargetSummary(target = target, navigation = navigation)
                        NavigateButton(target = target, onNavigateToPage = onNavigateToPage)
                    }

                    NavigationTab.Hizb -> {
                        if (navigation.hizbCount > 0) {
                            Stepper(
                                label = stringResource(R.string.goto_hizb_label),
                                value = state.hizb,
                                max = navigation.hizbCount,
                                detail = null,
                                onValue = { state = state.withHizb(navigator, it) },
                            )
                            val target = navigation.hizbTarget(state.hizb)
                            TargetSummary(target = target, navigation = navigation)
                            NavigateButton(target = target, onNavigateToPage = onNavigateToPage)
                        } else {
                            Text(
                                text = stringResource(R.string.mushaf_nav_no_target),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(top = RafiqSpacing.md))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(MushafNavigationTags.CLOSE),
                ) {
                    Text(text = stringResource(R.string.goto_close))
                }
            }
        }
    }
}

@Composable
private fun PageSection(
    text: String,
    onTextChange: (String) -> Unit,
    onNavigate: (Int) -> Unit,
) {
    val page = MushafPageNumber.parse(text)

    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        singleLine = true,
        label = { Text(text = stringResource(R.string.mushaf_page_number_label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag(MushafNavigationTags.PAGE_INPUT),
    )
    if (text.isNotEmpty() && page == null) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.mushaf_goto_invalid),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    Spacer(modifier = Modifier.height(RafiqSpacing.sm))
    Button(
        onClick = { page?.let(onNavigate) },
        enabled = page != null,
        modifier = Modifier.fillMaxWidth().testTag(MushafNavigationTags.CONFIRM),
    ) {
        Text(text = stringResource(R.string.goto_action))
    }
}

@Composable
private fun TargetSummary(target: MushafNavigationTarget?, navigation: MushafNavigation) {
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = if (target == null) {
            stringResource(R.string.mushaf_nav_no_target)
        } else {
            val reference = stringResource(
                R.string.goto_reference,
                navigation.surahName(target.reference.surah).orEmpty(),
                arabicIndic(target.reference.ayah),
            )
            reference + " · " + stringResource(R.string.mushaf_target_page, arabicIndic(target.page))
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NavigateButton(target: MushafNavigationTarget?, onNavigateToPage: (Int) -> Unit) {
    Spacer(modifier = Modifier.height(RafiqSpacing.sm))
    Button(
        onClick = { target?.let { onNavigateToPage(it.page) } },
        enabled = target != null,
        modifier = Modifier.fillMaxWidth().testTag(MushafNavigationTags.CONFIRM),
    ) {
        Text(text = stringResource(R.string.goto_action))
    }
}
