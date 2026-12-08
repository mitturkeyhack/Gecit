@file:OptIn(ExperimentalMaterial3Api::class)

package com.erkamyazilim.gecit.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkamyazilim.gecit.model.*
import com.erkamyazilim.gecit.ui.theme.Accent

/* ---------------- HOME ---------------- */

@Composable
fun HomeScreen(vm: GecitViewModel, onOpenMethod: () -> Unit, onOpenServers: () -> Unit, onToggle: () -> Unit) {
    val cfg by vm.config.collectAsState()
    val state by vm.state.collectAsState()
    val elapsed by vm.elapsed.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ElevatedCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SUNUCU", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    Text(serverLabel(cfg), fontWeight = FontWeight.Medium)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("MOD", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    Text(cfg.mode.name, fontWeight = FontWeight.Medium)
                }
            }
        }

        val statusText = when (state) {
            ConnState.DISCONNECTED -> "Bağlı değil"
            ConnState.CONNECTING -> "Bağlanıyor…"
            ConnState.CONNECTED -> "Bağlı"
        }
        Spacer(Modifier.height(4.dp))
        ConnectButton(state = state, onClick = onToggle)
        Text(statusText, color = MaterialTheme.colorScheme.outline)
        Text(formatElapsed(elapsed), fontSize = 24.sp, fontWeight = FontWeight.Medium)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("İndirme", "0 KB/s", Modifier.weight(1f))
            StatCard("Yükleme", "0 KB/s", Modifier.weight(1f))
        }

        ElevatedCard(Modifier.fillMaxWidth()) {
            Column {
                ListItem(
                    headlineContent = { Text("Bağlantı Metodu") },
                    supportingContent = { Text(methodSummary(cfg)) },
                    leadingContent = { Icon(Icons.Default.Tune, null) },
                    trailingContent = { Icon(Icons.Default.ChevronRight, null) },
                    modifier = Modifier.clickableRow(onOpenMethod)
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Sunucu Listesi / Özel Sunucu") },
                    leadingContent = { Icon(Icons.Default.Public, null) },
                    trailingContent = { Icon(Icons.Default.ChevronRight, null) },
                    modifier = Modifier.clickableRow(onOpenServers)
                )
            }
        }
    }
}

@Composable
private fun ConnectButton(state: ConnState, onClick: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "pulse")
    val scale by infinite.animateFloat(
        initialValue = 1f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "s"
    )
    val size = if (state == ConnState.CONNECTING) (120 * scale).dp else 120.dp
    val color = when (state) {
        ConnState.CONNECTED -> Accent
        else -> MaterialTheme.colorScheme.primary
    }
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(size).clip(CircleShape),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = color)
    ) {
        Icon(
            if (state == ConnState.DISCONNECTED) Icons.Default.PlayArrow else Icons.Default.Power,
            contentDescription = "Bağlan/Kes",
            modifier = Modifier.size(48.dp),
            tint = Color.White
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp)) {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/* ---------------- CONNECTION METHOD ---------------- */

@Composable
fun ConnectionMethodDialog(vm: GecitViewModel, onDismiss: () -> Unit) {
    val cfg by vm.config.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kaydet") } },
        title = { Text("Bağlantı Metodu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = cfg.mode == TransportMode.TCP,
                        onClick = { vm.update { it.copy(mode = TransportMode.TCP) } },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("TCP") }
                    SegmentedButton(
                        selected = cfg.mode == TransportMode.UDP,
                        onClick = { vm.update { it.copy(mode = TransportMode.UDP) } },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("UDP") }
                }
                CheckRow("IPv6'yı Tercih Et", cfg.preferIpv6) { v -> vm.update { it.copy(preferIpv6 = v) } }
                CheckRow("SNI Ana Bilgisayarını Kullan", cfg.useSni) { v -> vm.update { it.copy(useSni = v) } }
                if (cfg.useSni) {
                    OutlinedTextField(
                        value = cfg.sniHost,
                        onValueChange = { v -> vm.update { it.copy(sniHost = v) } },
                        label = { Text("SNI Ana Bilgisayarı (örn: example.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CheckRow("Özel HTTP Başlığı (Payload)", cfg.usePayload) { v -> vm.update { it.copy(usePayload = v) } }
                if (cfg.usePayload) {
                    OutlinedTextField(
                        value = cfg.bugHost,
                        onValueChange = { v -> vm.update { it.copy(bugHost = v) } },
                        label = { Text("Hedef / Bug Host (örn: m.example.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cfg.httpPayload,
                        onValueChange = { v -> vm.update { it.copy(httpPayload = v) } },
                        label = { Text("HTTP Başlık Şablonu") },
                        supportingContent = { Text("Etiketler: [host], [host_port], [protocol], [crlf]") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CheckRow("Proxy Kullan", cfg.useProxy) { v -> vm.update { it.copy(useProxy = v) } }
                if (cfg.useProxy) {
                    OutlinedTextField(
                        value = cfg.proxyHost,
                        onValueChange = { v -> vm.update { it.copy(proxyHost = v) } },
                        label = { Text("Proxy adresi") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cfg.proxyPort,
                        onValueChange = { v -> vm.update { it.copy(proxyPort = v.filter { c -> c.isDigit() }) } },
                        label = { Text("Proxy portu") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    )
}

/* ---------------- SERVERS ---------------- */

@Composable
fun ServerListScreen(vm: GecitViewModel) {
    val cfg by vm.config.collectAsState()
    var showCustom by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = cfg.serverPassword,
            onValueChange = { v -> vm.update { it.copy(serverPassword = v) } },
            label = { Text("Sunucu şifresi (Trojan)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Ücretsiz Sunucu Listesi", fontWeight = FontWeight.Medium, fontSize = 16.sp)
        DefaultServers.list.forEach { s ->
            val selected = cfg.selectedServerId == s.id
            OutlinedCard(
                Modifier.fillMaxWidth().clickableRow { vm.update { it.copy(selectedServerId = s.id) } },
                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                else CardDefaults.outlinedCardBorder()
            ) {
                ListItem(
                    headlineContent = { Text("${s.code} · ${s.country}") },
                    supportingContent = { Text("${s.host}:${s.port}") },
                    leadingContent = { Icon(Icons.Default.Public, null) },
                    trailingContent = { if (selected) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Özel Sunucu", fontWeight = FontWeight.Medium, fontSize = 16.sp)
        OutlinedButton(onClick = { showCustom = !showCustom }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Kendi sunucunu ekle")
        }
        if (showCustom) {
            OutlinedTextField(cfg.customHost, { v -> vm.update { it.copy(customHost = v) } },
                label = { Text("Sunucu adresi (IP/Domain)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(cfg.customPort, { v -> vm.update { it.copy(customPort = v.filter { c -> c.isDigit() }) } },
                label = { Text("Port") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(cfg.customSni, { v -> vm.update { it.copy(customSni = v) } },
                label = { Text("SNI (örn: example.com)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { vm.update { it.copy(selectedServerId = "custom") } }, modifier = Modifier.fillMaxWidth()) {
                Text("Özel sunucuyu seç")
            }
        }
    }
}

/* ---------------- SETTINGS ---------------- */

@Composable
fun SettingsScreen(vm: GecitViewModel) {
    val cfg by vm.config.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Görünüm")
        SwitchRow("Karanlık Tema", cfg.darkTheme) { v -> vm.update { it.copy(darkTheme = v) } }

        SectionTitle("Bağlantı")
        SwitchRow("Bağlantı Paylaşımı (Hotspot)", cfg.shareHotspot) { v -> vm.update { it.copy(shareHotspot = v) } }
        SwitchRow("IPv6 Tünelleme", cfg.preferIpv6) { v -> vm.update { it.copy(preferIpv6 = v) } }
        SwitchRow("Sıkıştırma (Zstd)", cfg.zstd) { v -> vm.update { it.copy(zstd = v) } }
        SwitchRow("Uzak DNS", cfg.remoteDns) { v -> vm.update { it.copy(remoteDns = v) } }
        OutlinedTextField(cfg.dnsPrimary, { v -> vm.update { it.copy(dnsPrimary = v) } },
            label = { Text("Öncelikli DNS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cfg.dnsSecondary, { v -> vm.update { it.copy(dnsSecondary = v) } },
            label = { Text("İkincil DNS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

/* ---------------- LOG ---------------- */

@Composable
fun LogScreen(vm: GecitViewModel) {
    val logs by vm.logs.collectAsState()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { vm.clearLogs() }) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Temizle") }
        }
        Surface(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(10.dp), color = Color(0xFF111111)) {
            LazyColumn(Modifier.padding(12.dp)) {
                items(logs) { line ->
                    Text(line, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }
    }
}

/* ---------------- TOOLS (Diğerleri) ---------------- */

@Composable
fun ToolsScreen() {
    var showId by remember { mutableStateOf(false) }
    val deviceId = remember { java.util.UUID.randomUUID().toString().replace("-", "").take(16) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Araçlar")
        ListItem(
            headlineContent = { Text("Kimlik (cihaz ID)") },
            leadingContent = { Icon(Icons.Default.Fingerprint, null) },
            modifier = Modifier.clickableRow { showId = true }
        )
        SectionTitle("Diğerleri")
        ListItem(headlineContent = { Text("Pil optimizasyonunu kapat") }, leadingContent = { Icon(Icons.Default.BatteryFull, null) })
        ListItem(headlineContent = { Text(""Her Zaman Açık VPN"") }, leadingContent = { Icon(Icons.Default.Shield, null) })
        ListItem(headlineContent = { Text("Sistem Ayarları") }, leadingContent = { Icon(Icons.Default.Settings, null) })
    }
    if (showId) {
        AlertDialog(
            onDismissRequest = { showId = false },
            confirmButton = { TextButton(onClick = { showId = false }) { Text("Kapat") } },
            title = { Text("Kimlik") },
            text = { Text(deviceId, fontFamily = FontFamily.Monospace) }
        )
    }
}

/* ---------------- ABOUT ---------------- */

@Composable
fun AboutScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Geçit", fontSize = 22.sp, fontWeight = FontWeight.Medium)
        Text(
            "Reklamsız, özel SNI ve özel HTTP başlığı destekli TLS tünel VPN istemcisi. Kendi sunucuna " +
                "standart TLS ile bağlanır ve tüm cihaz trafiğini güvenli tünele yönlendirir.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("Sürüm 0.1.0", color = MaterialTheme.colorScheme.outline)
    }
}

/* ---------------- DISCLOSURE (ilk açılış) ---------------- */

@Composable
fun DisclosureScreen(onAccept: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Geçit — Gizlilik Bilgilendirmesi", fontSize = 22.sp, fontWeight = FontWeight.Medium)
        Text(
            "Geçit, bağlandığınızda Android VPN hizmetini kullanır ve cihaz trafiğinizi sizin " +
                "seçtiğiniz kendi sunucunuza standart TLS üzerinden güvenli bir tünelle yönlendirir.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("• Trafiğiniz yalnızca sizin belirlediğiniz sunucuya gider.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("• Uygulama kişisel verinizi toplamaz, satmaz veya üçüncü taraflara göndermez.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("• Sertifika doğrulaması sistemin standart güven deposuyla yapılır.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("• VPN izni yalnızca siz "Bağlan" dediğinizde istenir.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) { Text("Anladım, kabul ediyorum") }
    }
}

/* ---------------- shared bits ---------------- */

@Composable private fun SectionTitle(t: String) {
    Text(t.uppercase(), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
}

@Composable private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickableRow { onChange(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Spacer(Modifier.width(4.dp)); Text(label)
    }
}

@Composable private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun serverLabel(c: GecitConfig): String = when (c.selectedServerId) {
    "" -> "Seçili değil"
    "custom" -> if (c.customHost.isBlank()) "Özel sunucu" else c.customHost
    else -> DefaultServers.list.firstOrNull { it.id == c.selectedServerId }?.code ?: "Seçili değil"
}

private fun methodSummary(c: GecitConfig): String {
    val parts = mutableListOf(c.mode.name)
    if (c.useSni && c.sniHost.isNotBlank()) parts.add("SNI: ${c.sniHost}")
    if (c.usePayload) parts.add("HTTP Başlığı")
    if (c.useProxy) parts.add("Proxy")
    return parts.joinToString(" · ")
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)


