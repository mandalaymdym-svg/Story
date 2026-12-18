package com.aistorystudio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aistorystudio.app.core.designsystem.AIStoryStudioTheme
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.navigation.StudioBottomNavBar
import com.aistorystudio.app.core.navigation.StudioNavHost
import com.aistorystudio.app.core.navigation.navigateTopLevel
import com.aistorystudio.app.core.navigation.studioPrimaryTabs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AIStoryStudioTheme {
                AIStoryStudioRoot()
            }
        }
    }
}

@Composable
fun AIStoryStudioRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelRoutes = studioPrimaryTabs.map { it.destination.route }.toSet()
    val showBottomBar = currentDestination?.route in topLevelRoutes

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = StudioColors.Obsidian,
        contentWindowInsets = WindowInsets(0.dp),
        bottomBar = {
            if (showBottomBar) {
                StudioBottomNavBar(
                    currentDestination = currentDestination,
                    onSelectTab = { destination ->
                        navController.navigateTopLevel(destination)
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            StudioNavHost(navController = navController)
        }
    }
}
