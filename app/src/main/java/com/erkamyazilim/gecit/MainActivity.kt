@file:OptIn(ExperimentalMaterial3Api::class)

package com.erkamyazilim.gecit

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import com.erkamyazilim.gecit.core.TunnelController
import com.erkamyazilim.gecit.model.ConnState
import com.erkamyazilim.gecit.service.GecitVpnService
import com.erkamyazilim.gecit.ui.*
import com.erkamyazilim.gecit.ui.theme.GecitTheme

class MainActivity : ComponentActivity() {
    private val vm: GecitViewModel by viewModels()
    private var pendingTarget: TunnelTarget? = null

    private val vpnPermLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                pendingTarget?.let { startVpn(it) }
            } else {
                TunnelController.log("VPN izni reddedildi")
            }
            pendingTarget = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra("gecit_selftest", false) == true) {
            runSelfTest(intent.getStringExtra("pw").orEmpty())
            return
        }
        enableEdgeToEdge()
        setContent {
            val cfg by vm.config.collectAsState()
            GecitTheme(darkTheme = cfg.darkTheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (!cfg.disclosureAccepted) {
                        DisclosureScreen(onAccept = { vm.update { it.copy(disclosureAccepted = true) } })
                    } else {
                        AppScaffold(vm, onToggle = ::onToggle)
                    }
                }
            }
        }
    }

    private fun onToggle() {
        when (TunnelController.state.value) {
            ConnState.DISCONNECTED -> {
                val target = vm.currentTarget()
                if (target == null) {
                    TunnelController.log("Önce bir sunucu seç (Sunucu Listesi / Özel Sunucu)")
                    return
                }
                val prep = VpnService.prepare(this)
                if (prep != null) {
                    pendingTarget = target
                    vpnPermLauncher.launch(prep)
                } else {
                    startVpn(target)
                }
            }
            else -> {
                val i = Intent(this, GecitVpnService::class.java).setAction(GecitVpnService.ACTION_STOP)
                ContextCompat.startForegroundService(this, i)
            }
        }
    }

    private fun startVpn(target: TunnelTarget) {
        val c = vm.config.value
        val i = Intent(this, GecitVpnService::class.java).apply {
            action = GecitVpnService.ACTION_START
            putExtra(GecitVpnService.EXTRA_HOST, target.host)
            putExtra(GecitVpnService.EXTRA_PORT, target.port)
            putExtra(GecitVpnService.EXTRA_SNI, target.sni)
            putExtra(GecitVpnService.EXTRA_PW, target.password)
            putExtra(GecitVpnService.EXTRA_DNS1, c.dnsPrimary)
            putExtra(GecitVpnService.EXTRA_DNS2, c.dnsSecondary)
            putExtra(GecitVpnService.EXTRA_USE_PAYLOAD, c.usePayload)
            putExtra(GecitVpnService.EXTRA_BUG_HOST, c.bugHost)
            putExtra(GecitVpnService.EXTRA_PAYLOAD, c.httpPayload)
        }
        ContextCompat.startForegroundService(this, i)
    }

    /** CI öz-testi: canlı sunucuya Trojan/TLS ile TCP tüneli açıp 1.1.1.1'e HTTP ister. */
    private fun runSelfTest(pw: String) {
        kotlin.concurrent.thread {
            val tag = "GecitSelfTest"
            try {
                val s = com.erkamyazilim.gecit.model.DefaultServers.list.first()
                android.util.Log.i(tag, "Baglanilan sunucu: ${s.host}:${s.port}")
                val ssl = com.erkamyazilim.gecit.net.TrojanClient.openTcp(
                    com.erkamyazilim.gecit.net.TrojanClient.Target(s.host, s.port, s.sni, pw),
                    "1.1.1.1", 80
                ) { true }
                ssl.outputStream.write("GET / HTTP/1.1\r\nHost: one.one.one.one\r\nConnection: close\r\n\r\n".toByteArray())
                ssl.outputStream.flush()
                val buf = ByteArray(256)
                val n = ssl.inputStream.read(buf)
                val head = if (n > 0) String(buf, 0, n) else ""
                if (head.startsWith("HTTP/")) android.util.Log.i(tag, "SELFTEST_OK ${head.lineSequence().first()}")
                else android.util.Log.e(tag, "SELFTEST_FAIL yanit=$head")
                ssl.close()
            } catch (e: Exception) {
                android.util.Log.e(tag, "SELFTEST_FAIL ${e.javaClass.simpleName}: ${e.message}")
            }
            finish()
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
private fun AppScaffold(vm: GecitViewModel, onToggle: () -> Unit) {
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
                Tab.HOME -> HomeScreen(vm, onOpenMethod = { showMethod = true }, onOpenServers = { showServers = true }, onToggle = onToggle)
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
