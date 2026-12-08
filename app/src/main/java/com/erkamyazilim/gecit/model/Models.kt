package com.erkamyazilim.gecit.model

enum class TransportMode { TCP, UDP }

enum class ConnState { DISCONNECTED, CONNECTING, CONNECTED }

data class ServerProfile(
    val id: String,
    val code: String,      // e.g. "DE1"
    val country: String,   // e.g. "Almanya"
    val host: String,
    val port: Int,
    val sni: String,
    val password: String = "",        // Trojan parolasi
    val protocol: String = "trojan",  // trojan-over-TLS
    val custom: Boolean = false
)

data class GecitConfig(
    val mode: TransportMode = TransportMode.TCP,
    val useSni: Boolean = true,
    val sniHost: String = "",
    val usePayload: Boolean = false,
    val bugHost: String = "",
    val httpPayload: String = "GET / HTTP/1.1[crlf]Host: [host][crlf]Upgrade: websocket[crlf]Connection: Upgrade[crlf][crlf]",
    val preferIpv6: Boolean = false,
    val useProxy: Boolean = false,
    val proxyHost: String = "",
    val proxyPort: String = "",
    val remoteDns: Boolean = true,
    val dnsPrimary: String = "8.8.8.8",
    val dnsSecondary: String = "1.1.1.1",
    val shareHotspot: Boolean = false,
    val zstd: Boolean = false,
    val darkTheme: Boolean = false,
    val selectedServerId: String = "",
    val customHost: String = "",
    val customPort: String = "443",
    val customSni: String = "",
    val serverPassword: String = "",
    val disclosureAccepted: Boolean = false
)

object DefaultServers {
    val list = listOf(
        ServerProfile(
            id = "de-oracle",
            code = "DE1",
            country = "Almanya (Frankfurt)",
            host = "92-6-221-205.sslip.io",
            port = 443,
            sni = "92-6-221-205.sslip.io",
            password = "",
            protocol = "trojan"
        )
    )
}

