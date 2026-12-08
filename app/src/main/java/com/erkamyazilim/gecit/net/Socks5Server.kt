package com.erkamyazilim.gecit.net

import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Yerel SOCKS5 sunucusu (127.0.0.1). hev-socks5-tunnel buna bağlanır; her bağlantı
 * Trojan/TLS üzerinden kendi sunucuna tünellenir. TCP CONNECT + UDP ASSOCIATE.
 */
class Socks5Server(
    private val port: Int,
    private val target: TrojanClient.Target,
    private val protect: (Socket) -> Boolean,
    private val log: (String) -> Unit
) {
    @Volatile private var running = false
    private var server: ServerSocket? = null

    fun start() {
        running = true
        thread(name = "socks5-accept") {
            try {
                val ss = ServerSocket()
                ss.bind(InetSocketAddress("127.0.0.1", port))
                server = ss
                log("SOCKS5 dinleniyor 127.0.0.1:$port")
                while (running) {
                    val c = ss.accept()
                    thread(name = "socks5-conn") { handle(c) }
                }
            } catch (e: Exception) {
                if (running) log("SOCKS5 accept hata: ${e.message}")
            }
        }
    }

    fun stop() {
        running = false
        try { server?.close() } catch (_: Exception) {}
    }

    private fun handle(client: Socket) {
        try {
            client.tcpNoDelay = true
            val cin = client.getInputStream()
            val cout = client.getOutputStream()

            // Greeting
            val ver = cin.read(); if (ver != 0x05) { client.close(); return }
            val n = cin.read()
            readN(cin, n)
            cout.write(byteArrayOf(0x05, 0x00)); cout.flush()

            // Request
            if (cin.read() != 0x05) { client.close(); return }
            val cmd = cin.read()
            cin.read() // RSV
            val atyp = cin.read()
            val host = when (atyp) {
                0x01 -> { val a = readN(cin, 4); a.joinToString(".") { (it.toInt() and 0xFF).toString() } }
                0x03 -> { val l = cin.read(); String(readN(cin, l), Charsets.US_ASCII) }
                0x04 -> { val a = readN(cin, 16); InetAddress.getByAddress(a).hostAddress ?: "" }
                else -> { client.close(); return }
            }
            val p = readN(cin, 2)
            val dport = ((p[0].toInt() and 0xFF) shl 8) or (p[1].toInt() and 0xFF)

            when (cmd) {
                0x01 -> handleConnect(client, cin, cout, host, dport)
                0x03 -> handleUdp(client, cout)
                else -> { reply(cout, 0x07); client.close() }
            }
        } catch (e: Exception) {
            try { client.close() } catch (_: Exception) {}
        }
    }

    private fun handleConnect(client: Socket, cin: InputStream, cout: OutputStream, host: String, dport: Int) {
        val upstream = try {
            TrojanClient.openTcp(target, host, dport, protect)
        } catch (e: Exception) {
            log("TCP tünel hata ($host:$dport): ${e.message}")
            reply(cout, 0x05); client.close(); return
        }
        reply(cout, 0x00)
        val uin = upstream.inputStream
        val uout = upstream.outputStream
        val t1 = thread { pipe(cin, uout) }
        pipe(uin, cout)
        t1.join(50)
        close(client); close(upstream)
    }

    private fun handleUdp(control: Socket, cout: OutputStream) {
        val relay = DatagramSocket(InetSocketAddress("127.0.0.1", 0))
        val localPort = relay.localPort
        // reply: bound addr 127.0.0.1 : localPort
        val resp = byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1,
            ((localPort ushr 8) and 0xFF).toByte(), (localPort and 0xFF).toByte())
        cout.write(resp); cout.flush()

        val upstream = try { TrojanClient.openUdp(target, protect) } catch (e: Exception) {
            log("UDP tünel hata: ${e.message}"); relay.close(); return
        }
        val uout = upstream.outputStream
        val clientAddr = java.util.concurrent.atomic.AtomicReference<InetSocketAddress?>(null)

        // Trojan -> SOCKS5 (yanıtlar)
        val down = thread {
            try {
                val uin = upstream.inputStream
                while (true) {
                    val pkt = TrojanClient.readUdp(uin)
                    val dst = clientAddr.get() ?: continue
                    val header = socksUdpHeader(pkt.host, pkt.port)
                    val buf = header + pkt.data
                    relay.send(DatagramPacket(buf, buf.size, dst.address, dst.port))
                }
            } catch (_: Exception) {}
        }

        // SOCKS5 -> Trojan (gidenler)
        val up = thread {
            try {
                val buf = ByteArray(65535)
                while (true) {
                    val dp = DatagramPacket(buf, buf.size)
                    relay.receive(dp)
                    clientAddr.set(dp.socketAddress as InetSocketAddress)
                    val parsed = parseSocksUdp(dp.data, dp.length) ?: continue
                    TrojanClient.writeUdp(uout, parsed.host, parsed.port, parsed.data, parsed.data.size)
                }
            } catch (_: Exception) {}
        }

        // control bağlantısı kapanınca UDP ilişkisini kapat
        try { control.getInputStream().read() } catch (_: Exception) {}
        relay.close(); close(upstream); up.interrupt(); down.interrupt()
    }

    private data class Parsed(val host: String, val port: Int, val data: ByteArray)

    private fun parseSocksUdp(b: ByteArray, len: Int): Parsed? {
        if (len < 7) return null
        var i = 3 // RSV(2)+FRAG(1)
        val atyp = b[i].toInt() and 0xFF; i++
        val host: String
        when (atyp) {
            0x01 -> { host = (0..3).joinToString(".") { (b[i + it].toInt() and 0xFF).toString() }; i += 4 }
            0x04 -> { val a = b.copyOfRange(i, i + 16); host = InetAddress.getByAddress(a).hostAddress ?: ""; i += 16 }
            0x03 -> { val l = b[i].toInt() and 0xFF; i++; host = String(b, i, l, Charsets.US_ASCII); i += l }
            else -> return null
        }
        val port = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF); i += 2
        val data = b.copyOfRange(i, len)
        return Parsed(host, port, data)
    }

    private fun socksUdpHeader(host: String, port: Int): ByteArray {
        val addr = TrojanClient.encodeAddress(host, port) // ATYP+ADDR+PORT
        return byteArrayOf(0, 0, 0) + addr
    }

    private fun reply(out: OutputStream, status: Int) {
        out.write(byteArrayOf(0x05, status.toByte(), 0x00, 0x01, 0, 0, 0, 0, 0, 0)); out.flush()
    }

    private fun pipe(input: InputStream, output: OutputStream) {
        val buf = ByteArray(16384)
        try {
            while (true) {
                val r = input.read(buf); if (r < 0) break
                output.write(buf, 0, r); output.flush()
            }
        } catch (_: Exception) {}
    }

    private fun readN(input: InputStream, n: Int): ByteArray {
        val b = ByteArray(n); var off = 0
        while (off < n) { val r = input.read(b, off, n - off); if (r < 0) throw java.io.EOFException(); off += r }
        return b
    }

    private fun close(s: Socket) { try { s.close() } catch (_: Exception) {} }
}
