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
    val custom: Boolean = false
)

data class GecitConfig(
    val mode: TransportMode = TransportMode.TCP,
    val useSni: Boolean = true,
    val sniHost: String = "",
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
    val disclosureAccepted: Boolean = false
)

object DefaultServers {
    val list = listOf(
        ServerProfile("de1", "DE1", "Almanya", "", 443, ""),
        ServerProfile("nl1", "NL1", "Hollanda", "", 443, ""),
        ServerProfile("us1", "US1", "ABD", "", 443, "")
    )
}
