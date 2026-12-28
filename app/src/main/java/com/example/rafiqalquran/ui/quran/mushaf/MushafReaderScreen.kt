package com.example.rafiqalquran.ui.quran.mushaf

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.data.preferences.MushafReadingMode
import com.example.rafiqalquran.data.quran.KfgqpcPageIndex
import com.example.rafiqalquran.data.quran.MadinahPage
import com.example.rafiqalquran.data.quran.MushafPageAssets
import com.example.rafiqalquran.data.quran.MushafPages
import com.example.rafiqalquran.data.quran.MushafSelection
import com.example.rafiqalquran.data.quran.QuranContent
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.ui.quran.arabicIndic
import kotlinx.coroutines.flow.distinctUntilChanged

private const val PAGE_ASPECT = 1595f / 2280f
private val SURFACE_PADDING = 8.dp
private val SPREAD_GUTTER = 2.dp

/**
 * The Madinah Mushaf reader.
 *
 * The printed page image is the reading surface; it is never covered by controls. The top bar, the
 * page surface and the bottom bar each own a slice of the screen, so a two-page landscape spread
 * stays fully visible instead of sliding under opaque toolbars. Images keep their original aspect
 * ratio (fit, never stretched or cropped) and the single-page fallback is used whenever a spread
 * would be too narrow to read.
 *
 * A pager screen may hold one page or a two-page spread, but the selected page stays an exact page
 * number in 1..604 ([MushafSelection]): choosing the left page of a visible spread updates the
 * indicator, the ayah sheet and the saved position without waiting for a page turn.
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
    var selectedPage by rememberSaveable { mutableIntStateOf(MushafPageAssets.coercePage(initialPage)) }
    var showGoTo by rememberSaveable { mutableStateOf(false) }
    var showAyahs by rememberSaveable { mutableStateOf(false) }

    val landscape = LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // The reader owns the whole decoded-page cache; leaving it releases the bitmaps immediately.
    DisposableEffect(Unit) {
        onDispose { MushafImageLoader.clear() }
    }

    LaunchedEffect(selectedPage) {
        onPageChanged(selectedPage)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(MushafColors.paper)) {
        val twoPage = MushafLayoutPolicy.useTwoPage(mode, landscape, maxWidth.value)
        val selection = remember(selectedPage, twoPage) { MushafSelection(selectedPage, twoPage) }

        Column(modifier = Modifier.fillMaxSize()) {
            MushafTopBar(
                currentPage = selectedPage,
                mode = mode,
                onBack = onBack,
                onModeChange = onModeChange,
                onGoToPage = { showGoTo = true },
                onShowAyahs = { showAyahs = true },
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (mode == MushafReadingMode.HORIZONTAL) {
                    key(twoPage) {
                        HorizontalMushaf(
                            selection = selection,
                            onSelect = { target -> selectedPage = MushafPageAssets.coercePage(target) },
                        )
                    }
                } else {
                    VerticalMushaf(
                        selectedPage = selectedPage,
                        onSelect = { target -> selectedPage = MushafPageAssets.coercePage(target) },
                    )
                }
            }

            MushafBottomBar(
                currentPage = selectedPage,
                onSelect = { target -> selectedPage = MushafPageAssets.coercePage(target) },
            )
        }
    }

    if (showGoTo) {
        GoToPageDialog(
            onDismiss = { showGoTo = false },
            onConfirm = { page ->
                showGoTo = false
                selectedPage = MushafPageAssets.coercePage(page)
            },
        )
    }

    if (showAyahs) {
        AyahSheet(
            page = pageIndex.page(selectedPage),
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
    selection: MushafSelection,
    onSelect: (Int) -> Unit,
) {
    val twoPage = selection.twoPage
    val screens = remember(twoPage) { MushafPageAssets.screenCount(twoPage) }
    val pagerState = rememberPagerState(initialPage = selection.screen, pageCount = { screens })
    val latestSelection by rememberUpdatedState(selection)
    val latestOnSelect by rememberUpdatedState(onSelect)

    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    val scrollLocked = MushafZoomLock.isLocked(zoomedPage)

    // Selection -> pager: only cross-screen jumps scroll; a selection inside the visible spread does not.
    LaunchedEffect(pagerState, selection.screen) {
        if (pagerState.currentPage != selection.screen) {
            pagerState.animateScrollToPage(selection.screen)
        }
    }

    // Pager -> selection: a user swipe chooses the spread's documented default (right-hand page) and
    // never overrides a programme-selected page whose spread is already on screen.
    LaunchedEffect(pagerState, twoPage) {
        snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { (screen, scrolling) ->
                if (!scrolling && screen != latestSelection.screen) {
                    latestOnSelect(MushafPageAssets.defaultSelectedPageOfScreen(screen, twoPage))
                }
            }
    }

    LaunchedEffect(selection.visiblePages) {
        zoomedPage = MushafZoomLock.onPageChanged(zoomedPage, selection.visiblePages)
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().padding(SURFACE_PADDING),
        userScrollEnabled = !scrollLocked,
    ) { screen ->
        val pages = remember(screen, twoPage) { MushafPageAssets.pagesOfScreen(screen, twoPage) }
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pages.forEachIndexed { index, page ->
                if (index > 0) Spacer(modifier = Modifier.width(SPREAD_GUTTER))
                MushafPageImage(
                    page = page,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onZoomChanged = { zoomed ->
                        zoomedPage = MushafZoomLock.onZoom(zoomedPage, page, zoomed)
                    },
                )
            }
        }
    }
}

@Composable
private fun VerticalMushaf(
    selectedPage: Int,
    onSelect: (Int) -> Unit,
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = MushafPageAssets.coercePage(selectedPage) - 1,
    )
    val latestOnSelect by rememberUpdatedState(onSelect)

    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    val scrollLocked = MushafZoomLock.isLocked(zoomedPage)

    // Only the settled stop updates the selected page, so scrolling never spams persistence.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { (scrolling, index) ->
                if (!scrolling) latestOnSelect(MushafPageAssets.coercePage(index + 1))
            }
    }

    LaunchedEffect(listState, selectedPage) {
        val index = MushafPageAssets.coercePage(selectedPage) - 1
        if (listState.firstVisibleItemIndex != index) {
            listState.animateScrollToItem(index)
        }
    }

    LaunchedEffect(selectedPage) {
        zoomedPage = MushafZoomLock.onPageChanged(zoomedPage, setOf(selectedPage))
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = SURFACE_PADDING, vertical = SURFACE_PADDING),
        userScrollEnabled = !scrollLocked,
    ) {
        items(count = MushafPageAssets.PAGE_COUNT) { index ->
            val page = index + 1
            MushafPageImage(
                page = page,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .aspectRatio(PAGE_ASPECT),
                onZoomChanged = { zoomed ->
                    zoomedPage = MushafZoomLock.onZoom(zoomedPage, page, zoomed)
                },
            )
        }
    }
}

@Composable
private fun MushafPageImage(
    page: Int,
    modifier: Modifier = Modifier,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val latestOnZoomChanged by rememberUpdatedState(onZoomChanged)
    var retryToken by remember(page) { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = modifier) {
        val targetWidth = with(density) { maxWidth.roundToPx() }
        val load by produceState<MushafPageLoad?>(initialValue = null, page, targetWidth, retryToken) {
            value = MushafImageLoader.load(context.assets, page, targetWidth)
        }

        var scale by remember(page) { mutableFloatStateOf(MushafZoom.MIN_SCALE) }
        var offset by remember(page) { mutableStateOf(Offset.Zero) }
        var viewport by remember { mutableStateOf(IntSize.Zero) }

        LaunchedEffect(page) {
            scale = MushafZoom.MIN_SCALE
            offset = Offset.Zero
            latestOnZoomChanged(false)
        }

        // A page that scrolls out of composition must never leave the scroller locked.
        DisposableEffect(page) {
            onDispose { latestOnZoomChanged(false) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewport = it }
                .clipToBounds()
                .pointerInput(page) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var reportedZoomed = scale > MushafZoom.ZOOMED_THRESHOLD
                        do {
                            val event = awaitPointerEvent()
                            val pointers = event.changes.count { it.pressed }
                            val alreadyZoomed = scale > MushafZoom.ZOOMED_THRESHOLD
                            // A single finger at 1x is left unconsumed so the page list scrolls.
                            if (pointers >= 2 || alreadyZoomed) {
                                val next = MushafZoom.transform(
                                    current = MushafZoomState(scale, offset),
                                    pan = event.calculatePan(),
                                    zoomChange = event.calculateZoom(),
                                    centroid = event.calculateCentroid(useCurrent = true),
                                    viewport = viewport,
                                )
                                scale = next.scale
                                offset = next.offset
                                if (next.isZoomed) {
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                                if (next.isZoomed != reportedZoomed) {
                                    reportedZoomed = next.isZoomed
                                    latestOnZoomChanged(next.isZoomed)
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (scale <= MushafZoom.ZOOMED_THRESHOLD) {
                            scale = MushafZoom.MIN_SCALE
                            offset = Offset.Zero
                            if (reportedZoomed) latestOnZoomChanged(false)
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            when (val state = load) {
                null -> Text(
                    text = stringResource(R.string.mushaf_loading_page),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MushafColors.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
                MushafPageLoad.Failed -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.mushaf_page_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { retryToken++ }) {
                        Text(text = stringResource(R.string.mushaf_retry))
                    }
                }
                is MushafPageLoad.Ready -> Image(
                    bitmap = state.bitmap,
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
    var menuExpanded by remember { mutableStateOf(false) }
    val moreDescription = stringResource(R.string.mushaf_more_options)

    Surface(color = MushafColors.bar, tonalElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(text = stringResource(R.string.reader_back))
            }
            Text(
                text = stringResource(
                    R.string.mushaf_page_indicator,
                    arabicIndic(currentPage),
                    arabicIndic(MushafPageAssets.PAGE_COUNT),
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MushafColors.ink,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            TextButton(onClick = onGoToPage, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(text = stringResource(R.string.mushaf_goto_short))
            }
            Box {
                TextButton(
                    onClick = { menuExpanded = true },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.semantics { contentDescription = moreDescription },
                ) {
                    Text(text = "\u22EE", style = MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.mushaf_ayahs)) },
                        onClick = {
                            menuExpanded = false
                            onShowAyahs()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(
                                    if (mode == MushafReadingMode.HORIZONTAL) {
                                        R.string.mushaf_mode_vertical
                                    } else {
                                        R.string.mushaf_mode_horizontal
                                    },
                                ),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onModeChange(
                                if (mode == MushafReadingMode.HORIZONTAL) {
                                    MushafReadingMode.VERTICAL
                                } else {
                                    MushafReadingMode.HORIZONTAL
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MushafBottomBar(
    currentPage: Int,
    onSelect: (Int) -> Unit,
) {
    val previous = MushafPageAssets.previousPage(currentPage)
    val next = MushafPageAssets.nextPage(currentPage)

    Surface(color = MushafColors.bar, tonalElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // In RTL the "previous" (lower page) sits on the right; the next page on the left.
            TextButton(
                onClick = { previous?.let(onSelect) },
                enabled = previous != null,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(text = stringResource(R.string.mushaf_previous_page))
            }
            Text(
                text = stringResource(
                    R.string.mushaf_page_indicator,
                    arabicIndic(currentPage),
                    arabicIndic(MushafPageAssets.PAGE_COUNT),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MushafColors.inkMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            TextButton(
                onClick = { next?.let(onSelect) },
                enabled = next != null,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(text = stringResource(R.string.mushaf_next_page))
            }
        }
    }
}

@Composable
private fun GoToPageDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val parsed = MushafPageNumber.parse(text)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.mushaf_go_to_page)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = MushafPageNumber.sanitizeInput(input) },
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.mushaf_page_number_label)) },
                )
                if (text.isNotEmpty() && parsed == null) {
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
            Button(onClick = { parsed?.let(onConfirm) }, enabled = parsed != null) {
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
