package com.example.rafiqalquran.ui.quran.mushaf

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Deterministic pinch/pan maths and the zoom→scroll-lock transitions. */
class MushafZoomTest {

    private val viewport = IntSize(1000, 2000)
    private val center = Offset(500f, 1000f)
    private val delta = 0.001f

    @Test
    fun scaleIsClampedBetweenOneAndFour() {
        val zoomIn = MushafZoom.transform(MushafZoomState(), Offset.Zero, 10f, center, viewport)
        assertEquals(4f, zoomIn.scale, delta)

        val zoomOut = MushafZoom.transform(MushafZoomState(3f, Offset(100f, 100f)), Offset.Zero, 0.01f, center, viewport)
        assertEquals(1f, zoomOut.scale, delta)
        assertEquals(Offset.Zero, zoomOut.offset)
    }

    @Test
    fun zoomingAtTheCenterKeepsTheImageCentered() {
        val zoomed = MushafZoom.transform(MushafZoomState(), Offset.Zero, 2f, center, viewport)

        assertEquals(2f, zoomed.scale, delta)
        assertEquals(0f, zoomed.offset.x, delta)
        assertEquals(0f, zoomed.offset.y, delta)
    }

    @Test
    fun theContentUnderTheFingersStaysUnderTheFingers() {
        val focal = Offset(300f, 400f)
        val zoomed = MushafZoom.transform(MushafZoomState(), Offset.Zero, 2f, focal, viewport)

        // Analytical result: offset = (focal - center) * (1 - scaleRatio).
        assertEquals(200f, zoomed.offset.x, delta)
        assertEquals(600f, zoomed.offset.y, delta)

        // Screen position of the content point that was under the focal point before the pinch.
        val screenX = center.x + (focal.x - center.x) * zoomed.scale + zoomed.offset.x
        val screenY = center.y + (focal.y - center.y) * zoomed.scale + zoomed.offset.y
        assertEquals(focal.x, screenX, delta)
        assertEquals(focal.y, screenY, delta)
    }

    @Test
    fun panIsClampedToTheScaledBounds() {
        val panned = MushafZoom.transform(
            current = MushafZoomState(2f, Offset.Zero),
            pan = Offset(10_000f, -10_000f),
            zoomChange = 1f,
            centroid = center,
            viewport = viewport,
        )

        assertEquals("max x is width * (scale - 1) / 2", 500f, panned.offset.x, delta)
        assertEquals(-1000f, panned.offset.y, delta)
    }

    @Test
    fun aSingleFingerAtOneXNeverMovesThePage() {
        val panned = MushafZoom.transform(
            current = MushafZoomState(),
            pan = Offset(120f, -80f),
            zoomChange = 1f,
            centroid = Offset(100f, 100f),
            viewport = viewport,
        )

        assertEquals(MushafZoomState(), panned)
    }

    @Test
    fun zoomingBackOutReleasesTheOffset() {
        val restored = MushafZoom.transform(
            current = MushafZoomState(2f, Offset(240f, 480f)),
            pan = Offset.Zero,
            zoomChange = 0.5f,
            centroid = center,
            viewport = viewport,
        )

        assertEquals(1f, restored.scale, delta)
        assertEquals(Offset.Zero, restored.offset)
    }

    @Test
    fun aZeroSizedViewportIsANoOp() {
        val state = MushafZoomState(2f, Offset(10f, 20f))
        assertEquals(state, MushafZoom.transform(state, Offset(5f, 5f), 1.5f, center, IntSize.Zero))
    }

    @Test
    fun zoomedThresholdKeepsSmallRoundingUnzoomed() {
        assertFalse(MushafZoomState(1f).isZoomed)
        assertFalse(MushafZoomState(1.005f).isZoomed)
        assertTrue(MushafZoomState(1.5f).isZoomed)
        assertTrue(MushafZoomState(4f).isZoomed)
    }

    @Test
    fun lockIsHeldOnlyWhileAnImageIsZoomed() {
        assertEquals(5, MushafZoomLock.onZoom(null, 5, true))
        assertTrue(MushafZoomLock.isLocked(5))

        assertNull("zooming out releases the lock", MushafZoomLock.onZoom(5, 5, false))
        assertFalse(MushafZoomLock.isLocked(null))

        assertEquals("another page taking the zoom moves the lock", 6, MushafZoomLock.onZoom(5, 6, true))
        assertEquals("zooming out elsewhere keeps the other page locked", 5, MushafZoomLock.onZoom(5, 6, false))
    }

    @Test
    fun aCancelledGestureReleasesTheLockWhenTheImageIsBackAtOneX() {
        // A cancelled gesture reports the final not-zoomed state exactly like a normal end.
        assertNull(MushafZoomLock.onZoom(4, 4, false))
    }

    @Test
    fun changingPageReleasesTheLockButStayingOnTheSamePageKeepsIt() {
        assertNull(MushafZoomLock.onPageChanged(5, listOf(6)))
        assertEquals("the facing page keeps the zoomed page on screen", 5, MushafZoomLock.onPageChanged(5, listOf(6, 5)))
        assertEquals(5, MushafZoomLock.onPageChanged(5, listOf(5)))
        assertNull(MushafZoomLock.onPageChanged(null, listOf(1)))
    }
}
