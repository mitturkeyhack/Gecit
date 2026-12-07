package com.erkamyazilim.gecit.core

import com.erkamyazilim.gecit.model.ConnState
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Servis ile arayüz arasında paylaşılan durum/günlük köprüsü. */
object TunnelController {
    val state = MutableStateFlow(ConnState.DISCONNECTED)
    val elapsed = MutableStateFlow(0L)
    val logs = MutableStateFlow(listOf(stamp("Geçit hazır")))

    fun setState(s: ConnState) { state.value = s }
    fun setElapsed(sec: Long) { elapsed.value = sec }

    fun log(msg: String) {
        logs.value = (logs.value + stamp(msg)).takeLast(500)
    }

    fun clearLogs() { logs.value = listOf(stamp("Günlük temizlendi")) }

    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private fun stamp(msg: String) = "[" + fmt.format(Date()) + "] " + msg
}
