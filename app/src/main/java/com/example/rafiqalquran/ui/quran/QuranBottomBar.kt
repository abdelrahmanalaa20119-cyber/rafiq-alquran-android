package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R

/** The agreed five destinations of the application shell. */
enum class QuranBottomDestination { Home, Prayer, Mushaf, Adhkar, More }

object QuranBottomBarTestTags {
    const val Bar = "quran_bottom_nav"
    const val Home = "nav_home"
    const val Prayer = "nav_prayer"
    const val Mushaf = "nav_mushaf"
    const val Adhkar = "nav_adhkar"
    const val More = "nav_more"
}

private data class BottomBarItem(
    val destination: QuranBottomDestination,
    val label: Int,
    val icon: Int,
    val tag: String,
    val enabled: Boolean,
)

private val bottomBarItems = listOf(
    BottomBarItem(
        destination = QuranBottomDestination.Home,
        label = R.string.nav_home,
        icon = R.drawable.ic_home,
        tag = QuranBottomBarTestTags.Home,
        enabled = true,
    ),
    BottomBarItem(
        destination = QuranBottomDestination.Prayer,
        label = R.string.nav_prayer,
        icon = R.drawable.ic_prayer,
        tag = QuranBottomBarTestTags.Prayer,
        enabled = false,
    ),
    BottomBarItem(
        destination = QuranBottomDestination.Mushaf,
        label = R.string.nav_mushaf,
        icon = R.drawable.ic_quran,
        tag = QuranBottomBarTestTags.Mushaf,
        enabled = true,
    ),
    BottomBarItem(
        destination = QuranBottomDestination.Adhkar,
        label = R.string.nav_adhkar,
        icon = R.drawable.ic_adhkar,
        tag = QuranBottomBarTestTags.Adhkar,
        enabled = false,
    ),
    BottomBarItem(
        destination = QuranBottomDestination.More,
        label = R.string.nav_more,
        icon = R.drawable.ic_more,
        tag = QuranBottomBarTestTags.More,
        enabled = false,
    ),
)

/**
 * Five-item shell navigation. Home and the existing Mushaf reader are real destinations; the
 * remaining future phases are disabled and visibly marked as coming soon. Readers hide this bar so
 * reading remains full-screen.
 */
@Composable
fun QuranBottomBar(
    activeDestination: QuranBottomDestination?,
    onSelectDestination: (QuranBottomDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            NavigationBar(
                modifier = Modifier.testTag(QuranBottomBarTestTags.Bar),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                bottomBarItems.forEach { item ->
                    BottomDestination(
                        item = item,
                        selected = activeDestination == item.destination,
                        onSelect = { onSelectDestination(item.destination) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.BottomDestination(
    item: BottomBarItem,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val label = stringResource(item.label)
    val soon = if (item.enabled) null else stringResource(R.string.home_soon)
    NavigationBarItem(
        selected = selected,
        onClick = onSelect,
        enabled = item.enabled,
        modifier = Modifier
            .testTag(item.tag)
            .semantics {
                if (soon != null) contentDescription = "$label، $soon"
            },
        icon = {
            Icon(
                painter = painterResource(item.icon),
                contentDescription = null,
            )
        },
        label = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = label)
                soon?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        alwaysShowLabel = true,
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
        ),
    )
}
