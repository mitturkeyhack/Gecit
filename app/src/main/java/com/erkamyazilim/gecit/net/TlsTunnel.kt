package com.erkamyazilim.gecit.net

import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket

/**
 * Standart TLS tünel bağlantısı.
 * - Sistem varsayılan TrustManager kullanılır (Let's Encrypt vb. zaten güvenilir).
 * - SNI, RFC standardına uygun olarak SSLParameters.setServerNames(SNIHostName) ile iletilir.
 * - TrustAllCerts gibi güvensiz yapı YOKTUR.
 */
object TlsTunnel {

    /**
     * Sunucuya TLS el sıkışması yapar. [protect] ham soketi VpnService.protect() ile
     * korur (sonsuz döngüyü önlemek için). Başarılı olursa açık SSLSocket döner.
     */
    fun connect(
        host: String,
        port: Int,
        sni: String?,
        timeoutMs: Int = 10_000,
        protect: (Socket) -> Boolean
    ): SSLSocket {
        val raw = Socket()
        if (!protect(raw)) {
            // protect başarısızsa yine deneriz; log üst katmanda tutulur.
        }
        raw.connect(InetSocketAddress(host, port), timeoutMs)

        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, null, null) // null trustManager => sistem varsayılanı
        val factory = ctx.socketFactory
        val ssl = factory.createSocket(raw, host, port, true) as SSLSocket

        val serverName = sni?.takeIf { it.isNotBlank() } ?: host
        val params: SSLParameters = ssl.sslParameters
        params.serverNames = listOf(SNIHostName(serverName))
        ssl.sslParameters = params

        ssl.soTimeout = timeoutMs
        ssl.startHandshake()
        return ssl
    }
}
