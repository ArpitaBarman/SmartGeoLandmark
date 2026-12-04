package edu.bracu.cse489.smartlandmarks

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bracu.cse489.smartlandmarks.ui.ActivityScreen
import edu.bracu.cse489.smartlandmarks.ui.AddViewScreen
import edu.bracu.cse489.smartlandmarks.ui.LandmarksScreen
import edu.bracu.cse489.smartlandmarks.ui.MapScreen
import edu.bracu.cse489.smartlandmarks.ui.theme.SmartLandmarksTheme
import kotlinx.coroutines.flow.collectLatest

private enum class AppTab(val label: String) {
    Map("Map"),
    Landmarks("Landmarks"),
    Activity("Activity"),
    AddView("Add/View"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartLandmarksApp(viewModel: MainViewModel) {
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Map) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    SmartLandmarksTheme(darkTheme = darkTheme) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Smart Landmarks") },
                    actions = {
                        IconButton(onClick = { viewModel.setDarkTheme(!darkTheme) }) {
                            Icon(
                                imageVector = if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (darkTheme) "Switch to light theme" else "Switch to dark theme",
                            )
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            AppTab.Map -> Icons.Default.Map
                            AppTab.Landmarks -> Icons.Default.Place
                            AppTab.Activity -> Icons.Default.History
                            AppTab.AddView -> Icons.Default.AddLocationAlt
                        }
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            when (selectedTab) {
                AppTab.Map -> MapScreen(viewModel, innerPadding)
                AppTab.Landmarks -> LandmarksScreen(viewModel, innerPadding)
                AppTab.Activity -> ActivityScreen(viewModel, innerPadding)
                AppTab.AddView -> AddViewScreen(viewModel, innerPadding)
            }
        }
    }
}
