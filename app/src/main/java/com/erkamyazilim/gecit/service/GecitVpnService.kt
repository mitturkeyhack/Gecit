package com.erkamyazilim.gecit.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.erkamyazilim.gecit.MainActivity
import com.erkamyazilim.gecit.R
import com.erkamyazilim.gecit.core.TunnelController
import com.erkamyazilim.gecit.model.ConnState
import com.erkamyazilim.gecit.net.Socks5Server
import com.erkamyazilim.gecit.net.TrojanClient
import java.io.File
import kotlin.concurrent.thread
import hev.htproxy.TProxyService

class GecitVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var socks5: Socks5Server? = null
    private var tproxyThread: Thread? = null
    private var timerThread: Thread? = null
    @Volatile private var active = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopTunnel(); return START_NOT_STICKY }
            else -> startTunnel(intent)
        }
        return START_STICKY
    }

    private fun startTunnel(intent: Intent?) {
        startForegroundCompat("Bağlanıyor…")
        TunnelController.setState(ConnState.CONNECTING)

        val host = intent?.getStringExtra(EXTRA_HOST).orEmpty()
        val port = intent?.getIntExtra(EXTRA_PORT, 443) ?: 443
        val sni = intent?.getStringExtra(EXTRA_SNI).orEmpty()
        val pw = intent?.getStringExtra(EXTRA_PW).orEmpty()
        val dns1 = intent?.getStringExtra(EXTRA_DNS1) ?: "8.8.8.8"
        val dns2 = intent?.getStringExtra(EXTRA_DNS2) ?: "1.1.1.1"
        val usePayload = intent?.getBooleanExtra(EXTRA_USE_PAYLOAD, false) ?: false
        val bugHost = intent?.getStringExtra(EXTRA_BUG_HOST).orEmpty()
        val payload = intent?.getStringExtra(EXTRA_PAYLOAD).orEmpty()

        if (host.isBlank()) { TunnelController.log("Hata: sunucu seçili değil."); stopTunnel(); return }
        if (pw.isBlank()) { TunnelController.log("Hata: sunucu şifresi boş. Ayarlar'dan şifreyi gir."); stopTunnel(); return }

        thread(name = "gecit-setup") {
            setupTunnel(host, port, sni, pw, dns1, dns2, usePayload, bugHost, payload)
        }
    }

    private fun setupTunnel(
        host: String,
        port: Int,
        sni: String,
        pw: String,
        dns1: String,
        dns2: String,
        usePayload: Boolean,
        bugHost: String,
        payload: String
    ) {
        try {
            val sniName = sni.ifBlank { host }
            val dialAddr = try {
                java.net.InetAddress.getByName(host).hostAddress ?: host
            } catch (e: Exception) {
                TunnelController.log("Sunucu adı çözülemedi ($host): ${e.message}"); stopTunnel(); return
            }
            val payloadNote = if (usePayload) " + HTTP Başlığı (${bugHost.ifBlank { sniName }})" else ""
            TunnelController.log("Tünel kuruluyor → $dialAddr:$port (SNI: $sniName)$payloadNote")

            val target = TrojanClient.Target(
                host = dialAddr,
                port = port,
                sni = sniName,
                password = pw,
                usePayload = usePayload,
                bugHost = bugHost,
                httpPayload = payload,
                log = { TunnelController.log(it) }
            )
            val s5 = Socks5Server(SOCKS_PORT, target, { sock -> protect(sock) }) { TunnelController.log(it) }
            s5.start()
            socks5 = s5

            val builder = Builder()
                .setSession("Geçit")
                .setMtu(1500)
                .addAddress("10.0.0.2", 32)
                .addDnsServer(dns1)
                .addRoute("0.0.0.0", 0)
            if (dns2.isNotBlank()) builder.addDnsServer(dns2)
            val pfd = builder.establish() ?: run { TunnelController.log("TUN açılamadı"); stopTunnel(); return }
            tun = pfd
            TunnelController.log("TUN açıldı, yönlendirme aktif")

            val cfg = File(filesDir, "gecit.yml")
            cfg.writeText(
                "tunnel:\n  mtu: 1500\n  ipv4: 10.0.0.2\n" +
                    "socks5:\n  port: $SOCKS_PORT\n  address: 127.0.0.1\n  udp: 'udp'\n"
            )
            active = true
            tproxyThread = thread(name = "tproxy") {
                TProxyService.TProxyStartService(cfg.absolutePath, pfd.fd)
            }

            TunnelController.setState(ConnState.CONNECTED)
            updateNotification("Bağlı")
            TunnelController.log("Bağlandı")

            val start = System.currentTimeMillis()
            timerThread = thread(name = "timer") {
                while (active) {
                    TunnelController.setElapsed((System.currentTimeMillis() - start) / 1000)
                    Thread.sleep(1000)
                }
            }
        } catch (e: Exception) {
            TunnelController.log("Bağlantı hatası: ${e.message ?: e.javaClass.simpleName}")
            stopTunnel()
        }
    }

    private fun stopTunnel() {
        active = false
        try { TProxyService.TProxyStopService() } catch (_: Exception) {}
        try { socks5?.stop() } catch (_: Exception) {}
        try { tun?.close() } catch (_: Exception) {}
        socks5 = null; tun = null
        TunnelController.setElapsed(0)
        TunnelController.setState(ConnState.DISCONNECTED)
        TunnelController.log("Bağlantı kesildi")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) { /* servisi durdurma */ }

    override fun onRevoke() { stopTunnel() }

    override fun onDestroy() { active = false; super.onDestroy() }

    private fun startForegroundCompat(text: String) {
        val n = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun buildNotification(text: String): Notification {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mgr.createNotificationChannel(NotificationChannel(CHANNEL, "Geçit VPN", NotificationManager.IMPORTANCE_LOW))
        }
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Geçit").setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true).setContentIntent(pi).build()
    }

    private fun updateNotification(text: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID, buildNotification(text))
    }

    companion object {
        const val ACTION_START = "com.erkamyazilim.gecit.START"
        const val ACTION_STOP = "com.erkamyazilim.gecit.STOP"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_SNI = "sni"
        const val EXTRA_PW = "pw"
        const val EXTRA_DNS1 = "dns1"
        const val EXTRA_DNS2 = "dns2"
        const val EXTRA_USE_PAYLOAD = "use_payload"
        const val EXTRA_BUG_HOST = "bug_host"
        const val EXTRA_PAYLOAD = "payload"
        private const val CHANNEL = "gecit_vpn"
        private const val NOTIF_ID = 1001
        private const val SOCKS_PORT = 10808
    }
}

