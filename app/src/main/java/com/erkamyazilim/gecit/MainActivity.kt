@file:OptIn(ExperimentalMaterial3Api::class)

package com.erkamyazilim.gecit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.erkamyazilim.gecit.ui.*
import com.erkamyazilim.gecit.ui.theme.GecitTheme

class MainActivity : ComponentActivity() {
    private val vm: GecitViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val cfg by vm.config.collectAsState()
            GecitTheme(darkTheme = cfg.darkTheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppScaffold(vm)
                }
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Ev", Icons.Default.Home),
    SETTINGS("Ayarlar", Icons.Default.Settings),
    LOG("Log", Icons.AutoMirrored.Filled.List),
    TOOLS("Diğerleri", Icons.Default.Apps),
    ABOUT("Hakkında", Icons.Default.Info)
}

@Composable
private fun AppScaffold(vm: GecitViewModel) {
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showMethod by remember { mutableStateOf(false) }
    var showServers by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tab == Tab.HOME) "Geçit" else tab.label) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { pad ->
        Surface(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                Tab.HOME -> HomeScreen(vm, onOpenMethod = { showMethod = true }, onOpenServers = { showServers = true })
                Tab.SETTINGS -> SettingsScreen(vm)
                Tab.LOG -> LogScreen(vm)
                Tab.TOOLS -> ToolsScreen()
                Tab.ABOUT -> AboutScreen()
            }
        }
    }

    if (showMethod) ConnectionMethodDialog(vm) { showMethod = false }
    if (showServers) {
        AlertDialog(
            onDismissRequest = { showServers = false },
            confirmButton = { TextButton(onClick = { showServers = false }) { Text("Kapat") } },
            title = { Text("Sunucular") },
            text = { ServerListScreen(vm) }
        )
    }
}
