package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.live.ZoyaState
import com.example.presentation.ZoyaViewModel
import com.example.presentation.screens.DeviceScreen
import com.example.presentation.screens.HistoryScreen
import com.example.presentation.screens.MainScreen
import com.example.presentation.screens.PermissionScreen
import com.example.presentation.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val viewModel: ZoyaViewModel = viewModel()
                val allPermissionsGranted by viewModel.allPermissionsGranted.collectAsState()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF020612)
                ) {
                    if (!allPermissionsGranted) {
                        PermissionScreen(
                            viewModel = viewModel,
                            onAllGranted = { viewModel.checkPermissions() }
                        )
                    } else {
                        ZoyaDashboard(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun ZoyaDashboard(viewModel: ZoyaViewModel) {
    var selectedTab by remember { mutableStateOf(0) }
    val zoyaState by viewModel.zoyaState.collectAsState()

    // Status bar indicator neon color
    val indicatorColor = when (zoyaState) {
        ZoyaState.IDLE -> Color(0xFF00D2FF)
        ZoyaState.LISTENING -> Color(0xFF00F2FE)
        ZoyaState.THINKING -> Color(0xFFB026FF)
        ZoyaState.SPEAKING -> Color(0xFFFF00D4)
        ZoyaState.EXECUTING -> Color(0xFF00FFBD)
        ZoyaState.ERROR -> Color(0xFFFF3B30)
        ZoyaState.RECONNECTING -> Color(0xFFFFAC1C)
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF081225),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("dashboard_bottom_bar")
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = "Voice") },
                    label = { Text("Zoya") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = Color.White,
                        unselectedIconColor = Color.Gray,
                        unselectedTextColor = Color.Gray,
                        indicatorColor = indicatorColor
                    ),
                    modifier = Modifier.testTag("tab_voice")
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Computer, contentDescription = "Computers") },
                    label = { Text("Laptops") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = Color.White,
                        unselectedIconColor = Color.Gray,
                        unselectedTextColor = Color.Gray,
                        indicatorColor = indicatorColor
                    ),
                    modifier = Modifier.testTag("tab_laptops")
                )

                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.History, contentDescription = "Audit Activities") },
                    label = { Text("Audit") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = Color.White,
                        unselectedIconColor = Color.Gray,
                        unselectedTextColor = Color.Gray,
                        indicatorColor = indicatorColor
                    ),
                    modifier = Modifier.testTag("tab_audit")
                )

                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Configurations") },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = Color.White,
                        unselectedIconColor = Color.Gray,
                        unselectedTextColor = Color.Gray,
                        indicatorColor = indicatorColor
                    ),
                    modifier = Modifier.testTag("tab_settings")
                )
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = Color.Transparent
        ) {
            when (selectedTab) {
                0 -> MainScreen(viewModel = viewModel)
                1 -> DeviceScreen(viewModel = viewModel)
                2 -> HistoryScreen(viewModel = viewModel)
                3 -> SettingsScreen(viewModel = viewModel)
            }
        }
    }
}
