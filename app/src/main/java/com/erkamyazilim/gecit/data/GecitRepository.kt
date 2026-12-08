package com.erkamyazilim.gecit.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.erkamyazilim.gecit.model.GecitConfig
import com.erkamyazilim.gecit.model.TransportMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "gecit_config")

class GecitRepository(private val context: Context) {

    private object Keys {
        val mode = stringPreferencesKey("mode")
        val useSni = booleanPreferencesKey("use_sni")
        val sniHost = stringPreferencesKey("sni_host")
        val usePayload = booleanPreferencesKey("use_payload")
        val bugHost = stringPreferencesKey("bug_host")
        val httpPayload = stringPreferencesKey("http_payload")
        val preferIpv6 = booleanPreferencesKey("prefer_ipv6")
        val useProxy = booleanPreferencesKey("use_proxy")
        val proxyHost = stringPreferencesKey("proxy_host")
        val proxyPort = stringPreferencesKey("proxy_port")
        val remoteDns = booleanPreferencesKey("remote_dns")
        val dnsPrimary = stringPreferencesKey("dns_primary")
        val dnsSecondary = stringPreferencesKey("dns_secondary")
        val shareHotspot = booleanPreferencesKey("share_hotspot")
        val zstd = booleanPreferencesKey("zstd")
        val darkTheme = booleanPreferencesKey("dark_theme")
        val selectedServerId = stringPreferencesKey("selected_server")
        val customHost = stringPreferencesKey("custom_host")
        val customPort = stringPreferencesKey("custom_port")
        val customSni = stringPreferencesKey("custom_sni")
        val serverPassword = stringPreferencesKey("server_password")
        val disclosureAccepted = booleanPreferencesKey("disclosure_accepted")
    }

    val config: Flow<GecitConfig> = context.dataStore.data.map { p ->
        GecitConfig(
            mode = if (p[Keys.mode] == "UDP") TransportMode.UDP else TransportMode.TCP,
            useSni = p[Keys.useSni] ?: true,
            sniHost = p[Keys.sniHost] ?: "",
            usePayload = p[Keys.usePayload] ?: false,
            bugHost = p[Keys.bugHost] ?: "",
            httpPayload = p[Keys.httpPayload]
                ?: "GET / HTTP/1.1[crlf]Host: [host][crlf]Upgrade: websocket[crlf]Connection: Upgrade[crlf][crlf]",
            preferIpv6 = p[Keys.preferIpv6] ?: false,
            useProxy = p[Keys.useProxy] ?: false,
            proxyHost = p[Keys.proxyHost] ?: "",
            proxyPort = p[Keys.proxyPort] ?: "",
            remoteDns = p[Keys.remoteDns] ?: true,
            dnsPrimary = p[Keys.dnsPrimary] ?: "8.8.8.8",
            dnsSecondary = p[Keys.dnsSecondary] ?: "1.1.1.1",
            shareHotspot = p[Keys.shareHotspot] ?: false,
            zstd = p[Keys.zstd] ?: false,
            darkTheme = p[Keys.darkTheme] ?: false,
            selectedServerId = p[Keys.selectedServerId] ?: "",
            customHost = p[Keys.customHost] ?: "",
            customPort = p[Keys.customPort] ?: "443",
            customSni = p[Keys.customSni] ?: "",
            serverPassword = p[Keys.serverPassword] ?: "",
            disclosureAccepted = p[Keys.disclosureAccepted] ?: false
        )
    }

    suspend fun save(c: GecitConfig) {
        context.dataStore.edit { p ->
            p[Keys.mode] = c.mode.name
            p[Keys.useSni] = c.useSni
            p[Keys.sniHost] = c.sniHost
            p[Keys.usePayload] = c.usePayload
            p[Keys.bugHost] = c.bugHost
            p[Keys.httpPayload] = c.httpPayload
            p[Keys.preferIpv6] = c.preferIpv6
            p[Keys.useProxy] = c.useProxy
            p[Keys.proxyHost] = c.proxyHost
            p[Keys.proxyPort] = c.proxyPort
            p[Keys.remoteDns] = c.remoteDns
            p[Keys.dnsPrimary] = c.dnsPrimary
            p[Keys.dnsSecondary] = c.dnsSecondary
            p[Keys.shareHotspot] = c.shareHotspot
            p[Keys.zstd] = c.zstd
            p[Keys.darkTheme] = c.darkTheme
            p[Keys.selectedServerId] = c.selectedServerId
            p[Keys.customHost] = c.customHost
            p[Keys.customPort] = c.customPort
            p[Keys.customSni] = c.customSni
            p[Keys.serverPassword] = c.serverPassword
            p[Keys.disclosureAccepted] = c.disclosureAccepted
        }
    }
}

