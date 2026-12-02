package app.redlib.mobile.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.nav.Routes

enum class MainTab(val route: String, val navRoute: String, val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    HOME(Routes.HOME, Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    COMMUNITIES(Routes.COMMUNITIES, Routes.COMMUNITIES, "Communities", Icons.AutoMirrored.Filled.ViewList, Icons.AutoMirrored.Outlined.ViewList),
    SEARCH(Routes.SEARCH, Routes.search(), "Search", Icons.Filled.Search, Icons.Outlined.Search),
    SETTINGS(Routes.SETTINGS, Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun MainBottomBar(current: MainTab) {
    val navigator = LocalNavigator.current
    NavigationBar {
        MainTab.entries.forEach { tab ->
            val selected = tab == current
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) navigator.switchTab(tab.navRoute) },
                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, tab.label) },
                label = { Text(tab.label) },
            )
        }
    }
}
