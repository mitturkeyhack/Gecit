package com.erkamyazilim.gecit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.erkamyazilim.gecit.core.TunnelController
import com.erkamyazilim.gecit.data.GecitRepository
import com.erkamyazilim.gecit.model.ConnState
import com.erkamyazilim.gecit.model.DefaultServers
import com.erkamyazilim.gecit.model.GecitConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TunnelTarget(val host: String, val port: Int, val sni: String, val password: String)

class GecitViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = GecitRepository(app)

    val config: StateFlow<GecitConfig> = repo.config
        .stateIn(viewModelScope, SharingStarted.Eagerly, GecitConfig())

    val state: StateFlow<ConnState> = TunnelController.state
    val elapsed: StateFlow<Long> = TunnelController.elapsed
    val logs: StateFlow<List<String>> = TunnelController.logs

    fun update(block: (GecitConfig) -> GecitConfig) {
        viewModelScope.launch { repo.save(block(config.value)) }
    }

    fun clearLogs() = TunnelController.clearLogs()

    /** Seçili sunucudan bağlanılacak hedefi çözer; eksikse null. */
    fun currentTarget(): TunnelTarget? {
        val c = config.value
        return when (c.selectedServerId) {
            "custom" -> {
                val port = c.customPort.toIntOrNull() ?: 443
                if (c.customHost.isBlank()) null
                else TunnelTarget(c.customHost, port, c.customSni.ifBlank { if (c.useSni) c.sniHost else "" }, c.serverPassword)
            }
            "" -> null
            else -> {
                val s = DefaultServers.list.firstOrNull { it.id == c.selectedServerId }
                if (s == null || s.host.isBlank()) null
                else TunnelTarget(s.host, s.port, s.sni.ifBlank { if (c.useSni) c.sniHost else "" }, s.password.ifBlank { c.serverPassword })
            }
        }
    }
}

fun formatElapsed(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
