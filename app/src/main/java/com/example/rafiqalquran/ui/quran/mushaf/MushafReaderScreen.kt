package com.example.rafiqalquran.ui.quran.mushaf

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.preferences.MushafReadingMode
import com.example.rafiqalquran.data.quran.KfgqpcPageIndex
import com.example.rafiqalquran.data.quran.MadinahPage
import com.example.rafiqalquran.data.quran.MushafPageAssets
import com.example.rafiqalquran.data.quran.MushafPages
import com.example.rafiqalquran.data.quran.QuranContent
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.ui.quran.arabicIndic
import kotlinx.coroutines.flow.distinctUntilChanged

private const val MAX_ZOOM = 4f
private val TWO_PAGE_MIN_WIDTH = 640.dp
private const val PAGE_ASPECT = 1595f / 2280f

/**
 * The Madinah Mushaf reader.
 *
 * The printed page image is the reading surface; nothing is drawn over it. Two layouts are offered
 * and both read the same bundled KFGQPC 1441 pages offline: a right-to-left horizontal page turn, and
 * a continuous vertical scroll. Landscape uses a two-page spread only when the screen is wide enough
 * to stay readable, otherwise a single page.
 *
 * Ayah access is a *separate* sheet that lists the exact Uthmani text of the current page's ayahs; it
 * never overlays text on the image and never claims tap-to-ayah coordinates the edition lacks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafReaderScreen(
    pageIndex: KfgqpcPageIndex,
    content: QuranContent,
    initialPage: Int,
    mode: MushafReadingMode,
    onModeChange: (MushafReadingMode) -> Unit,
    onPageChanged: (Int) -> Unit,
    onOpenAyah: (QuranReference) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentPage by rememberSaveable { mutableIntStateOf(MushafPageAssets.coercePage(initialPage)) }
    var pendingPage by remember { mutableStateOf<Int?>(null) }
    var showGoTo by rememberSaveable { mutableStateOf(false) }
    var showAyahs by rememberSaveable { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Box(modifier = modifier.fillMaxSize().background(MushafColors.paper)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val twoPage = mode == MushafReadingMode.HORIZONTAL && landscape && maxWidth >= TWO_PAGE_MIN_WIDTH

            if (mode == MushafReadingMode.HORIZONTAL) {
                key(twoPage) {
                    HorizontalMushaf(
                        twoPage = twoPage,
                        currentPage = currentPage,
                        pendingPage = pendingPage,
                        onPendingConsumed = { pendingPage = null },
                        onPageSettled = { page ->
                            currentPage = page
                            onPageChanged(page)
                        },
                    )
                }
            } else {
                VerticalMushaf(
                    currentPage = currentPage,
                    pendingPage = pendingPage,
                    onPendingConsumed = { pendingPage = null },
                    onPageSettled = { page ->
                        currentPage = page
                        onPageChanged(page)
                    },
                )
            }
        }

        MushafTopBar(
            currentPage = currentPage,
            mode = mode,
            onBack = onBack,
            onModeChange = onModeChange,
            onGoToPage = { showGoTo = true },
            onShowAyahs = { showAyahs = true },
        )

        MushafBottomBar(
            currentPage = currentPage,
            onPrevious = { MushafPageAssets.previousPage(currentPage)?.let { pendingPage = it } },
            onNext = { MushafPageAssets.nextPage(currentPage)?.let { pendingPage = it } },
        )
    }

    if (showGoTo) {
        GoToPageDialog(
            onDismiss = { showGoTo = false },
            onConfirm = { page ->
                showGoTo = false
                pendingPage = MushafPageAssets.coercePage(page)
            },
        )
    }

    if (showAyahs) {
        val page = pageIndex.page(currentPage)
        AyahSheet(
            page = page,
            content = content,
            onDismiss = { showAyahs = false },
            onOpenAyah = { reference ->
                showAyahs = false
                onOpenAyah(reference)
            },
        )
    }
}

@Composable
private fun HorizontalMushaf(
    twoPage: Boolean,
    currentPage: Int,
    pendingPage: Int?,
    onPendingConsumed: () -> Unit,
    onPageSettled: (Int) -> Unit,
) {
    val screens = remember(twoPage) { MushafPageAssets.screenCount(twoPage) }
    val initialScreen = remember { MushafPageAssets.screenIndexOf(currentPage, twoPage) }
    val pagerState = rememberPagerState(initialPage = initialScreen, pageCount = { screens })
    var zoomLocked by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { screen ->
            zoomLocked = false
            onPageSettled(MushafPageAssets.pageOfScreen(screen, twoPage))
        }
    }

    LaunchedEffect(pendingPage) {
        val target = pendingPage ?: return@LaunchedEffect
        pagerState.animateScrollToPage(MushafPageAssets.screenIndexOf(target, twoPage))
        onPendingConsumed()
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !zoomLocked,
    ) { screen ->
        val pages = remember(screen, twoPage) { pageImagesForScreen(screen, twoPage) }
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
            pages.forEach { page ->
                MushafPageImage(
                    page = page,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onZoomChanged = { active -> if (active) zoomLocked = true },
                )
            }
        }
    }
}

@Composable
private fun VerticalMushaf(
    currentPage: Int,
    pendingPage: Int?,
    onPendingConsumed: () -> Unit,
    onPageSettled: (Int) -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = MushafPageAssets.coercePage(currentPage) - 1)

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().collect { index ->
            onPageSettled(MushafPageAssets.coercePage(index + 1))
        }
    }

    LaunchedEffect(pendingPage) {
        val target = pendingPage ?: return@LaunchedEffect
        listState.animateScrollToItem(MushafPageAssets.coercePage(target) - 1)
        onPendingConsumed()
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(count = MushafPageAssets.PAGE_COUNT) { index ->
            MushafPageImage(
                page = index + 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .aspectRatio(PAGE_ASPECT),
                onZoomChanged = {},
            )
        }
    }
}

private fun pageImagesForScreen(screen: Int, twoPage: Boolean): List<Int> =
    if (twoPage) {
        MushafPageAssets.twoPageScreens().getOrElse(screen) { listOf(1) }
    } else {
        listOf(MushafPageAssets.pageOfScreen(screen, false))
    }

@Composable
private fun MushafPageImage(
    page: Int,
    modifier: Modifier = Modifier,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val targetWidth = with(density) { maxWidth.roundToPx() }
        val image by produceState<ImageBitmap?>(initialValue = null, page, targetWidth) {
            value = MushafImageLoader.load(context.assets, page, targetWidth)
        }

        var scale by remember(page) { mutableFloatStateOf(1f) }
        var offset by remember(page) { mutableStateOf(Offset.Zero) }
        var container by remember { mutableStateOf(IntSize.Zero) }

        LaunchedEffect(page) {
            scale = 1f
            offset = Offset.Zero
            onZoomChanged(false)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { container = it }
                .clipToBounds()
                .pointerInput(page) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                        scale = next
                        offset = if (next <= 1f) {
                            Offset.Zero
                        } else {
                            val maxX = (container.width * (next - 1f)) / 2f
                            val maxY = (container.height * (next - 1f)) / 2f
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                        onZoomChanged(next > 1.01f)
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            val bitmap = image
            if (bitmap == null) {
                Text(
                    text = stringResource(R.string.mushaf_loading_page),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MushafColors.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.mushaf_page_content_desc, arabicIndic(page)),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun MushafTopBar(
    currentPage: Int,
    mode: MushafReadingMode,
    onBack: () -> Unit,
    onModeChange: (MushafReadingMode) -> Unit,
    onGoToPage: () -> Unit,
    onShowAyahs: () -> Unit,
) {
    Surface(color = MushafColors.bar, tonalElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text(text = stringResource(R.string.reader_back)) }
            Text(
                text = stringResource(R.string.mushaf_page_indicator, arabicIndic(currentPage), arabicIndic(MushafPageAssets.PAGE_COUNT)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MushafColors.ink,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onGoToPage) { Text(text = stringResource(R.string.mushaf_go_to_page)) }
            TextButton(onClick = onShowAyahs) { Text(text = stringResource(R.string.mushaf_ayahs)) }
            TextButton(
                onClick = {
                    onModeChange(
                        if (mode == MushafReadingMode.HORIZONTAL) MushafReadingMode.VERTICAL
                        else MushafReadingMode.HORIZONTAL,
                    )
                },
            ) {
                Text(
                    text = stringResource(
                        if (mode == MushafReadingMode.HORIZONTAL) R.string.mushaf_mode_vertical
                        else R.string.mushaf_mode_horizontal,
                    ),
                )
            }
        }
    }
}

@Composable
private fun MushafBottomBar(
    currentPage: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(color = MushafColors.bar, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // In RTL the "previous" (lower page) sits on the right; the next page on the left.
                TextButton(onClick = onPrevious, enabled = MushafPageAssets.previousPage(currentPage) != null) {
                    Text(text = stringResource(R.string.mushaf_previous_page))
                }
                Text(
                    text = stringResource(R.string.mushaf_page_indicator, arabicIndic(currentPage), arabicIndic(MushafPageAssets.PAGE_COUNT)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MushafColors.inkMuted,
                )
                TextButton(onClick = onNext, enabled = MushafPageAssets.nextPage(currentPage) != null) {
                    Text(text = stringResource(R.string.mushaf_next_page))
                }
            }
        }
    }
}

@Composable
private fun GoToPageDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && MushafPageAssets.isValidPage(parsed)

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.mushaf_go_to_page)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.mushaf_page_number_label)) },
                )
                if (text.isNotEmpty() && !valid) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.mushaf_goto_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { parsed?.let(onConfirm) }, enabled = valid) {
                Text(text = stringResource(R.string.goto_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.goto_close)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AyahSheet(
    page: MadinahPage?,
    content: QuranContent,
    onDismiss: () -> Unit,
    onOpenAyah: (QuranReference) -> Unit,
) {
    val ayahs = remember(page, content) {
        page?.let { MushafPages.ayahsOf(content, it) }.orEmpty()
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = if (page != null) {
                    stringResource(R.string.mushaf_ayahs_of_page, arabicIndic(page.page))
                } else {
                    stringResource(R.string.mushaf_ayahs)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MushafColors.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                items(ayahs, key = { it.reference.toString() }) { ayah ->
                    val surahName = content.surah(ayah.surah)?.nameArabic.orEmpty()
                    TextButton(
                        onClick = { onOpenAyah(ayah.reference) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(
                                    R.string.mushaf_ayah_reference,
                                    surahName,
                                    arabicIndic(ayah.ayah),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MushafColors.accent,
                            )
                            Text(
                                text = ayah.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MushafColors.ink,
                            )
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Quiet palette for the reading surface: warm paper, deep ink, restrained emerald/gold accents. */
private object MushafColors {
    val paper = androidx.compose.ui.graphics.Color(0xFFF7F3E8)
    val bar = androidx.compose.ui.graphics.Color(0xFFFCFAF3)
    val ink = androidx.compose.ui.graphics.Color(0xFF24201A)
    val inkMuted = androidx.compose.ui.graphics.Color(0xFF6B6357)
    val accent = androidx.compose.ui.graphics.Color(0xFF8A6D2F)
}
