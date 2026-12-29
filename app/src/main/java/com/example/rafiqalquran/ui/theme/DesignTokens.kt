package com.example.rafiqalquran.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared spacing scale for the home shell and the screens that adopt it. */
object RafiqSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val section = 28.dp
    val page = 20.dp
}

/** Corner radii chosen for quiet, contemporary surfaces rather than decorative arches. */
object RafiqRadii {
    val small = 12.dp
    val medium = 18.dp
    val large = 24.dp
    val hero = 28.dp
    val pill = 999.dp
}

object RafiqSizes {
    /** Reading-first content stays bounded on tablets instead of stretching edge to edge. */
    val contentMaxWidth = 760.dp
    val headerLogo = 44.dp
    val quickIcon = 42.dp
    val minTouchTarget = 48.dp
    val heroAccentWidth = 28.dp
    val heroAccentHeight = 2.dp
    val verseBadgeMinSize = 32.dp
    val sheetMaxHeight = 600.dp
}

/**
 * Reading-specific measurements.
 *
 * The Quran text uses the bundled reader font. These values keep the surah reader calm and
 * consistent across themes without changing any verse content or reference.
 */
object RafiqReader {
    val contentMaxWidth = 760.dp
    val sidePadding = 20.dp
    val bottomPadding = 56.dp
    val ayahVerticalPadding = 10.dp
    val ayahControlSpacing = 6.dp
    val quranTextSize = 27.sp
    val quranLineHeight = 46.sp
    val basmalaTextSize = 26.sp
    val basmalaLineHeight = 46.sp
}

object RafiqElevations {
    val bar = 2.dp
}

val RafiqShapes = Shapes(
    extraSmall = RoundedCornerShape(RafiqRadii.small),
    small = RoundedCornerShape(RafiqRadii.small),
    medium = RoundedCornerShape(RafiqRadii.medium),
    large = RoundedCornerShape(RafiqRadii.large),
    extraLarge = RoundedCornerShape(RafiqRadii.hero),
)
