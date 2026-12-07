package com.erkamyazilim.gecit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.erkamyazilim.gecit.data.GecitRepository
import com.erkamyazilim.gecit.model.ConnState
import com.erkamyazilim.gecit.model.GecitConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GecitViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = GecitRepository(app)

    val config: StateFlow<GecitConfig> = repo.config
        .stateIn(viewModelScope, SharingStarted.Eagerly, GecitConfig())

    private val _state = MutableStateFlow(ConnState.DISCONNECTED)
    val state: StateFlow<ConnState> = _state

    private val _elapsed = MutableStateFlow(0L)
    val elapsed: StateFlow<Long> = _elapsed

    private val _logs = MutableStateFlow<List<String>>(
        listOf(
            stamp("Geçit v0.1.0"),
            stamp("Hazır — bağlantı için sunucu seçin")
        )
    )
    val logs: StateFlow<List<String>> = _logs

    fun update(block: (GecitConfig) -> GecitConfig) {
        viewModelScope.launch { repo.save(block(config.value)) }
    }

    fun clearLogs() { _logs.value = listOf(stamp("Günlük temizlendi")) }

    private fun log(msg: String) { _logs.value = _logs.value + stamp(msg) }

    fun toggleConnection() {
        when (_state.value) {
            ConnState.DISCONNECTED -> connect()
            else -> disconnect()
        }
    }

    private fun connect() {
        _state.value = ConnState.CONNECTING
        log("Bağlanılıyor…")
        viewModelScope.launch {
            // Aşama 3'te buraya gerçek VpnService + TLS tünel bağlanır.
            delay(900)
            log("Not: tünel motoru Aşama 3'te eklenecek")
            _state.value = ConnState.CONNECTED
            log("Hazır (demo durumu)")
            val start = System.currentTimeMillis()
            while (_state.value == ConnState.CONNECTED) {
                _elapsed.value = (System.currentTimeMillis() - start) / 1000
                delay(1000)
            }
        }
    }

    private fun disconnect() {
        _state.value = ConnState.DISCONNECTED
        _elapsed.value = 0
        log("Bağlantı kesildi")
    }

    companion object {
        private val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        fun stamp(msg: String) = "[" + fmt.format(Date()) + "] " + msg
    }
}

fun formatElapsed(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
