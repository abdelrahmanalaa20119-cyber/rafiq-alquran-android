package com.example.rafiqalquran.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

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
    val heroHeight = 360.dp
    val heroMinHeight = 280.dp
    val headerLogo = 44.dp
    val quickIcon = 42.dp
    val minTouchTarget = 48.dp
    val bottomBarHeight = 80.dp
}

val RafiqShapes = Shapes(
    extraSmall = RoundedCornerShape(RafiqRadii.small),
    small = RoundedCornerShape(RafiqRadii.small),
    medium = RoundedCornerShape(RafiqRadii.medium),
    large = RoundedCornerShape(RafiqRadii.large),
    extraLarge = RoundedCornerShape(RafiqRadii.hero),
)
