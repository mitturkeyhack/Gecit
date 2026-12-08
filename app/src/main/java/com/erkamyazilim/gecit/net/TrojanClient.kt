package com.erkamyazilim.gecit.net

import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket

/**
 * Trojan protokolü (TLS üzerinden). Sadece standart Trojan: parola SHA-224 hex +
 * CRLF + komut + hedef adres + CRLF. Kendi sunucuna (Xray Trojan inbound) bağlanır.
 */
object TrojanClient {

    data class Target(val host: String, val port: Int, val sni: String, val password: String)

    private const val CMD_CONNECT = 0x01
    private const val CMD_UDP = 0x03
    private val CRLF = byteArrayOf(0x0D, 0x0A)

    private fun passwordHashHex(pw: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-224")
        val digest = md.digest(pw.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(56)
        for (b in digest) hex.append("%02x".format(b.toInt() and 0xFF))
        return hex.toString().toByteArray(Charsets.US_ASCII)
    }

    /** SOCKS5 adres biçimi: ATYP + ADDR + PORT(2, big-endian). */
    fun encodeAddress(host: String, port: Int): ByteArray {
        val out = ArrayList<Byte>(host.length + 8)
        val ipv4 = parseIpv4(host)
        val ipv6 = if (ipv4 == null) parseIpv6(host) else null
        when {
            ipv4 != null -> { out.add(0x01); ipv4.forEach { out.add(it) } }
            ipv6 != null -> { out.add(0x04); ipv6.forEach { out.add(it) } }
            else -> {
                val h = host.toByteArray(Charsets.US_ASCII)
                out.add(0x03); out.add((h.size and 0xFF).toByte()); h.forEach { out.add(it) }
            }
        }
        out.add(((port ushr 8) and 0xFF).toByte())
        out.add((port and 0xFF).toByte())
        return out.toByteArray()
    }

    private fun openTls(t: Target, protect: (Socket) -> Boolean): SSLSocket {
        val raw = Socket()
        protect(raw)
        raw.connect(InetSocketAddress(t.host, t.port), 10_000)
        raw.tcpNoDelay = true
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, null, null) // sistem TrustManager
        val ssl = ctx.socketFactory.createSocket(raw, t.host, t.port, true) as SSLSocket
        val sni = t.sni.ifBlank { t.host }
        val p: SSLParameters = ssl.sslParameters
        p.serverNames = listOf(SNIHostName(sni))
        ssl.sslParameters = p
        ssl.startHandshake()
        return ssl
    }

    /** TCP CONNECT tüneli: başlık yazılır, ardından soket ham aktarıma hazırdır. */
    fun openTcp(t: Target, destHost: String, destPort: Int, protect: (Socket) -> Boolean): SSLSocket {
        val ssl = openTls(t, protect)
        val out = ssl.outputStream
        out.write(passwordHashHex(t.password))
        out.write(CRLF)
        out.write(CMD_CONNECT)
        out.write(encodeAddress(destHost, destPort))
        out.write(CRLF)
        out.flush()
        return ssl
    }

    /** UDP ilişkisi: başlık cmd=UDP (0.0.0.0:0) yazılır; paketler framing ile taşınır. */
    fun openUdp(t: Target, protect: (Socket) -> Boolean): SSLSocket {
        val ssl = openTls(t, protect)
        val out = ssl.outputStream
        out.write(passwordHashHex(t.password))
        out.write(CRLF)
        out.write(CMD_UDP)
        out.write(encodeAddress("0.0.0.0", 0))
        out.write(CRLF)
        out.flush()
        return ssl
    }

    /** Trojan UDP paketi: ATYP+ADDR+PORT + LEN(2) + CRLF + payload. */
    fun writeUdp(out: OutputStream, host: String, port: Int, data: ByteArray, len: Int) {
        out.write(encodeAddress(host, port))
        out.write((len ushr 8) and 0xFF)
        out.write(len and 0xFF)
        out.write(CRLF)
        out.write(data, 0, len)
        out.flush()
    }

    data class UdpPacket(val host: String, val port: Int, val data: ByteArray)

    fun readUdp(input: InputStream): UdpPacket {
        val din = DataInputStream(input)
        val atyp = din.readUnsignedByte()
        val host: String
        when (atyp) {
            0x01 -> { val a = ByteArray(4); din.readFully(a); host = a.joinToString(".") { (it.toInt() and 0xFF).toString() } }
            0x04 -> { val a = ByteArray(16); din.readFully(a); host = ipv6ToString(a) }
            0x03 -> { val l = din.readUnsignedByte(); val a = ByteArray(l); din.readFully(a); host = String(a, Charsets.US_ASCII) }
            else -> throw java.io.IOException("bad atyp $atyp")
        }
        val port = (din.readUnsignedByte() shl 8) or din.readUnsignedByte()
        val len = (din.readUnsignedByte() shl 8) or din.readUnsignedByte()
        din.readUnsignedByte(); din.readUnsignedByte() // CRLF
        val payload = ByteArray(len)
        din.readFully(payload)
        return UdpPacket(host, port, payload)
    }

    private fun parseIpv4(s: String): ByteArray? {
        val parts = s.split(".")
        if (parts.size != 4) return null
        val b = ByteArray(4)
        for (i in 0..3) { val v = parts[i].toIntOrNull() ?: return null; if (v !in 0..255) return null; b[i] = v.toByte() }
        return b
    }

    private fun parseIpv6(s: String): ByteArray? {
        if (!s.contains(":")) return null
        return try {
            val a = java.net.InetAddress.getByName(s)
            if (a.address.size == 16) a.address else null
        } catch (e: Exception) { null }
    }

    private fun ipv6ToString(a: ByteArray): String =
        (0 until 16 step 2).joinToString(":") { "%02x%02x".format(a[it].toInt() and 0xFF, a[it + 1].toInt() and 0xFF) }
}
