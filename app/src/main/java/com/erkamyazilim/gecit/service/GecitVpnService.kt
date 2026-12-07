package com.erkamyazilim.gecit.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.erkamyazilim.gecit.MainActivity
import com.erkamyazilim.gecit.R
import com.erkamyazilim.gecit.core.TunnelController
import com.erkamyazilim.gecit.model.ConnState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.net.ssl.SSLSocket

class GecitVpnService : VpnService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var worker: Job? = null
    private var tun: ParcelFileDescriptor? = null
    private var ssl: SSLSocket? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopTunnel(); return START_NOT_STICKY }
            else -> startTunnel(intent)
        }
        return START_STICKY
    }

    private fun startTunnel(intent: Intent?) {
        startForeground(NOTIF_ID, buildNotification("Bağlanıyor…"))
        TunnelController.setState(ConnState.CONNECTING)

        val host = intent?.getStringExtra(EXTRA_HOST).orEmpty()
        val port = intent?.getIntExtra(EXTRA_PORT, 443) ?: 443
        val sni = intent?.getStringExtra(EXTRA_SNI).orEmpty()
        val dns1 = intent?.getStringExtra(EXTRA_DNS1) ?: "8.8.8.8"
        val dns2 = intent?.getStringExtra(EXTRA_DNS2) ?: "1.1.1.1"
        val ipv6 = intent?.getBooleanExtra(EXTRA_IPV6, false) ?: false

        if (host.isBlank()) {
            TunnelController.log("Hata: sunucu adresi boş. Önce sunucu seç.")
            stopTunnel()
            return
        }

        worker = scope.launch {
            try {
                TunnelController.log("TLS el sıkışması başladı → $host:$port")
                TunnelController.log("SNI: " + (sni.ifBlank { host }))
                val socket = com.erkamyazilim.gecit.net.TlsTunnel.connect(
                    host = host, port = port, sni = sni, protect = { s -> protect(s) }
                )
                ssl = socket
                TunnelController.log("TLS bağlandı: " + socket.session.protocol + " / " + socket.session.cipherSuite)

                val builder = Builder()
                    .setSession("Geçit")
                    .setMtu(1500)
                    .addAddress("10.0.0.2", 32)
                    .addDnsServer(dns1)
                if (dns2.isNotBlank()) builder.addDnsServer(dns2)
                if (ipv6) builder.addAddress("fd00::2", 128)
                // Not: tüm trafiği yönlendiren varsayılan rota (0.0.0.0/0) ve
                // paket pompası (tun2socks) Aşama 3b'de eklenecek. Şimdilik
                // internet karartılmıyor; sadece TLS kontrol bağlantısı doğrulanıyor.

                tun = builder.establish()
                TunnelController.log("TUN arayüzü açıldı (yönlendirme Aşama 3b)")

                TunnelController.setState(ConnState.CONNECTED)
                updateNotification("Bağlı")

                val start = System.currentTimeMillis()
                while (isActive) {
                    TunnelController.setElapsed((System.currentTimeMillis() - start) / 1000)
                    delay(1000)
                }
            } catch (e: Exception) {
                TunnelController.log("Bağlantı hatası: " + (e.message ?: e.javaClass.simpleName))
                stopTunnel()
            }
        }
    }

    private fun stopTunnel() {
        worker?.cancel()
        worker = null
        try { ssl?.close() } catch (_: Exception) {}
        try { tun?.close() } catch (_: Exception) {}
        ssl = null
        tun = null
        TunnelController.setElapsed(0)
        TunnelController.setState(ConnState.DISCONNECTED)
        TunnelController.log("Bağlantı kesildi")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(text: String): Notification {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, "Geçit VPN", NotificationManager.IMPORTANCE_LOW)
            mgr.createNotificationChannel(ch)
        }
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Geçit")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }

    private fun updateNotification(text: String) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(NOTIF_ID, buildNotification(text))
    }

    companion object {
        const val ACTION_START = "com.erkamyazilim.gecit.START"
        const val ACTION_STOP = "com.erkamyazilim.gecit.STOP"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_SNI = "sni"
        const val EXTRA_DNS1 = "dns1"
        const val EXTRA_DNS2 = "dns2"
        const val EXTRA_IPV6 = "ipv6"
        private const val CHANNEL = "gecit_vpn"
        private const val NOTIF_ID = 1001
    }
}
