package com.aistorystudio.app.core.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import com.aistorystudio.app.core.designsystem.StudioColors

data class StudioNavTab(
    val destination: StudioDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val studioPrimaryTabs = listOf(
    StudioNavTab(
        destination = StudioDestination.Home,
        label = "ပင်မ",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    ),
    StudioNavTab(
        destination = StudioDestination.Projects,
        label = "ပရောဂျက်",
        selectedIcon = Icons.Filled.Folder,
        unselectedIcon = Icons.Outlined.Folder,
        testTag = "nav_tab_projects"
    ),
    StudioNavTab(
        destination = StudioDestination.Create,
        label = "ဖန်တီးမည်",
        selectedIcon = Icons.Filled.AddCircle,
        unselectedIcon = Icons.Outlined.AddCircleOutline,
        testTag = "nav_tab_create"
    ),
    StudioNavTab(
        destination = StudioDestination.AiStudio,
        label = "AI စတူဒီယို",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_ai_studio"
    ),
    StudioNavTab(
        destination = StudioDestination.Settings,
        label = "ဆက်တင်",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun StudioBottomNavBar(
    currentDestination: androidx.navigation.NavDestination?,
    onSelectTab: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Column(modifier = modifier) {
        HorizontalDivider(thickness = 1.dp, color = StudioColors.GoldSubtleBorder)
        NavigationBar(
            containerColor = StudioColors.Charcoal,
            contentColor = StudioColors.PrimaryText,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            studioPrimaryTabs.forEach { tab ->
                val selected = currentDestination?.hierarchy?.any { it.route == tab.destination.route } == true
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab.destination) },
                    modifier = Modifier.testTag(tab.testTag),
                    icon = {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = StudioColors.Obsidian,
                        selectedTextColor = StudioColors.PrimaryGold,
                        indicatorColor = StudioColors.PrimaryGold,
                        unselectedIconColor = StudioColors.SecondaryText,
                        unselectedTextColor = StudioColors.SecondaryText
                    )
                )
            }
        }
    }
}
