package com.example.rafiqalquran.ui.quran.mushaf

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize

/** Scale and translation of one page, in the page box's pixel coordinates. */
data class MushafZoomState(
    val scale: Float = MushafZoom.MIN_SCALE,
    val offset: Offset = Offset.Zero,
) {
    val isZoomed: Boolean get() = scale > MushafZoom.ZOOMED_THRESHOLD
}

/**
 * Pinch/pan maths for a page image, kept pure so the focal-point and clamping behaviour can be
 * tested without a device.
 *
 * The page is scaled about the pivot point under the pinch centroid, then translated by the drag and
 * clamped so no empty margin appears and the image can never be dragged off its box.
 */
object MushafZoom {

    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f

    /** A scale this close to 1 is still "not zoomed"; avoids jitter around the threshold. */
    const val ZOOMED_THRESHOLD = 1.01f

    /**
     * Applies one gesture step.
     *
     * @param pan drag in pixels since the previous step.
     * @param zoomChange relative pinch factor (1 = no pinch); values are clamped, not trusted.
     * @param centroid pinch centroid in the page box, so the content under the fingers stays put.
     * @param viewport page box size; a zero size leaves the state untouched.
     */
    fun transform(
        current: MushafZoomState,
        pan: Offset,
        zoomChange: Float,
        centroid: Offset,
        viewport: IntSize,
        maxScale: Float = MAX_SCALE,
    ): MushafZoomState {
        if (viewport.width <= 0 || viewport.height <= 0 || !zoomChange.isFinite()) return current

        val clampedMax = maxScale.coerceAtLeast(MIN_SCALE)
        val from = current.scale.coerceIn(MIN_SCALE, clampedMax)
        val to = (from * zoomChange.coerceAtLeast(0.0001f)).coerceIn(MIN_SCALE, clampedMax)

        if (to <= MIN_SCALE + 0.0001f) return MushafZoomState()

        val centerX = viewport.width / 2f
        val centerY = viewport.height / 2f
        val ratio = to / from
        val x = (centroid.x - centerX) * (1f - ratio) + current.offset.x * ratio + pan.x
        val y = (centroid.y - centerY) * (1f - ratio) + current.offset.y * ratio + pan.y

        val maxX = viewport.width * (to - 1f) / 2f
        val maxY = viewport.height * (to - 1f) / 2f
        return MushafZoomState(
            scale = to,
            offset = Offset(
                x = x.coerceIn(-maxX, maxX),
                y = y.coerceIn(-maxY, maxY),
            ),
        )
    }
}

/**
 * Tracks which page currently holds the zoom, so the surrounding scroller can be locked only while
 * an image is actually zoomed.
 *
 * Pure transitions: a zoom-out or a cancelled gesture releases the lock, changing page releases it,
 * and leaving the composition simply drops the state.
 */
object MushafZoomLock {

    fun isLocked(activePage: Int?): Boolean = activePage != null

    /** Records a zoom change for [page]; returns the page that should hold the lock, if any. */
    fun onZoom(activePage: Int?, page: Int, zoomed: Boolean): Int? = when {
        zoomed -> page
        activePage == page -> null
        else -> activePage
    }

    /**
     * Drops the lock only when the zoomed page leaves the visible set.
     *
     * Selecting the facing page of a spread keeps the zoomed page on screen, so its lock must stay;
     * moving to another spread (or page) releases it, as does disposal of the page image.
     */
    fun onPageChanged(activePage: Int?, visiblePages: Collection<Int>): Int? =
        if (activePage != null && activePage !in visiblePages) null else activePage
}
