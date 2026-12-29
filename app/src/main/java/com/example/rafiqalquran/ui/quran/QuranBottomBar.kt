package com.example.rafiqalquran.ui.quran

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.R
import com.example.rafiqalquran.ui.theme.RafiqSizes

object QuranBottomBarTestTags {
    const val Bar = "quran_bottom_nav"
    const val Home = "nav_home"
    const val Quran = "nav_quran"
    const val Bookmarks = "nav_bookmarks"
}

/**
 * Three compact, real destinations only. Readers hide this bar so reading stays full-screen.
 */
@Composable
fun QuranBottomBar(
    activeTab: QuranTab,
    onSelectTab: (QuranTab) -> Unit,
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
                modifier = Modifier.height(RafiqSizes.bottomBarHeight).testTag(QuranBottomBarTestTags.Bar),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                BottomDestination(
                    tab = QuranTab.Home,
                    activeTab = activeTab,
                    label = R.string.nav_home,
                    icon = R.drawable.ic_home,
                    tag = QuranBottomBarTestTags.Home,
                    onSelectTab = onSelectTab,
                )
                BottomDestination(
                    tab = QuranTab.QuranIndex,
                    activeTab = activeTab,
                    label = R.string.nav_quran,
                    icon = R.drawable.ic_quran,
                    tag = QuranBottomBarTestTags.Quran,
                    onSelectTab = onSelectTab,
                )
                BottomDestination(
                    tab = QuranTab.Bookmarks,
                    activeTab = activeTab,
                    label = R.string.nav_bookmarks,
                    icon = R.drawable.ic_bookmark_outline,
                    tag = QuranBottomBarTestTags.Bookmarks,
                    onSelectTab = onSelectTab,
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomDestination(
    tab: QuranTab,
    activeTab: QuranTab,
    label: Int,
    icon: Int,
    tag: String,
    onSelectTab: (QuranTab) -> Unit,
) {
    NavigationBarItem(
        selected = activeTab == tab,
        onClick = { onSelectTab(tab) },
        modifier = Modifier.testTag(tag),
        icon = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
            )
        },
        label = { Text(text = stringResource(label)) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}
