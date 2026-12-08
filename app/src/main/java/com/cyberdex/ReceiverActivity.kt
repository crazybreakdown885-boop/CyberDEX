package com.cyberdex

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.*
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaFormat
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom
import javax.crypto.SecretKey
import kotlin.concurrent.thread

class ReceiverActivity : Activity(), SurfaceHolder.Callback {
    private lateinit var status: TextView
    @Volatile private var running = true
    @Volatile private var server: ServerSocket? = null
    @Volatile private var client: Socket? = null
    @Volatile private var decoder: MediaCodec? = null
    private var discoverySocket: DatagramSocket? = null
    private val pairingPin = "%06d".format(SecureRandom().nextInt(1_000_000))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(12, 12, 12, 12); setBackgroundColor(Color.rgb(5, 8, 12))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(12, 12, 12, 12)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(15, 23, 32)); cornerRadius = 18f; setStroke(1, Color.rgb(0, 110, 145))
            }
        }
        card.addView(TextView(this).apply { text = "cyberDEX / RECEPTOR"; textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
        card.addView(TextView(this).apply { text = "CÓDIGO DE PAREAMENTO"; textSize = 10f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(0,8,0,2) })
        card.addView(TextView(this).apply { text = pairingPin; textSize = 28f; typeface = android.graphics.Typeface.MONOSPACE; setTextColor(Color.rgb(0,207,255)); gravity = Gravity.CENTER })
        status = TextView(this).apply {
            text = "Iniciando…"; textSize = 12f; gravity = Gravity.CENTER; setTextColor(Color.LTGRAY); setPadding(0,8,0,0)
        }
        card.addView(status); root.addView(card, LinearLayout.LayoutParams(-1,-2))
        val video = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val surface = SurfaceView(this); video.addView(surface, FrameLayout.LayoutParams(-1,-1))
        root.addView(video, LinearLayout.LayoutParams(-1,0,1f).apply { topMargin=10; bottomMargin=10 })
        root.addView(Button(this).apply { text="Parar receptor"; isAllCaps=false; setOnClickListener { stopReceiver(); finish() } },
            LinearLayout.LayoutParams(-1,48))
        setContentView(root)
        surface.holder.addCallback(this)
        startDiscovery()
    }

    private fun interfaceAddresses(): List<Pair<String,String>> {
        val result = mutableListOf<Pair<String,String>>()
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val net = interfaces.nextElement()
                if (!net.isUp || net.isLoopback) continue
                val addresses = net.inetAddresses
                while (addresses.hasMoreElements()) {
                    val a = addresses.nextElement()
                    if (!a.isLoopbackAddress && a is java.net.Inet4Address && !a.hostAddress.orEmpty().startsWith("169.254.")) {
                        val n = net.name.lowercase()
                        val kind = if (n.contains("rndis") || n.contains("usb") || n.startsWith("eth")) "USB/RNDIS" else "Wi-Fi/rede"
                        result.add(kind to (a.hostAddress ?: ""))
                    }
                }
            }
        } catch (_: Exception) {}
        return result.distinct()
    }

    private fun updateWaitingStatus(prefix: String = "Servidor ativo") {
        val addresses = interfaceAddresses()
        val detail = if (addresses.isEmpty()) "Sem IP de rede"
            else addresses.joinToString("  •  ") { "${it.first}: ${it.second}" }
        runOnUiThread { if (running) status.text = "$prefix • $detail • Porta 5000 • PIN $pairingPin" }
    }

    private fun startDiscovery() {
        thread(name = "cyberdex-discovery") {
            try {
                val ds = DatagramSocket(null)
                discoverySocket = ds
                ds.reuseAddress = true
                ds.broadcast = true
                ds.bind(java.net.InetSocketAddress(5001))
                ds.soTimeout = 1000
                val buffer = ByteArray(256)
                while (running) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        ds.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        if (msg == "CYBERDEX_DISCOVER_V1") {
                            val reply = "CYBERDEX_HERE_V1|$pairingPin|5000".toByteArray(Charsets.UTF_8)
                            ds.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                        }
                    } catch (_: java.net.SocketTimeoutException) {}
                }
            } catch (e: Exception) {
                if (running) runOnUiThread { status.text = "Busca automática indisponível: ${e.message}" }
            } finally { try { discoverySocket?.close() } catch (_: Exception) {} }
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        updateWaitingStatus("Aguardando transmissor")
        thread(name = "cyberdex-server") { listen(holder.surface) }
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
    override fun surfaceDestroyed(holder: SurfaceHolder) { stopReceiver() }

    private fun listen(surface: Surface) {
        try {
            val s = ServerSocket()
            s.reuseAddress = true
            s.bind(java.net.InetSocketAddress(5000))
            server = s
            updateWaitingStatus()
            val socket = s.accept()
            if (!running) { socket.close(); return }
            client = socket; socket.tcpNoDelay = true; socket.keepAlive = true; socket.soTimeout = 15000
            val input = DataInputStream(socket.getInputStream())
            val output = java.io.DataOutputStream(socket.getOutputStream())
            if (input.readInt() != SenderService.MAGIC) throw IllegalStateException("Protocolo inválido")
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            output.write(salt); output.flush()
            val key = StreamCrypto.deriveKey(pairingPin, salt)
            val proof = ByteArray(32); input.readFully(proof)
            val authenticated = StreamCrypto.proofMatches(key, proof)
            output.writeInt(if (authenticated) 1 else 0); output.flush()
            if (!authenticated) throw SecurityException("PIN incorreto")
            val noncePrefix = ByteArray(4); input.readFully(noncePrefix)
            socket.soTimeout = 0
            var expectedCounter = 0L
            runOnUiThread { status.text = "Pareado • preparando decodificador…" }
            val header = readEncrypted(input, key, noncePrefix, expectedCounter++)
            val headerIn = DataInputStream(ByteArrayInputStream(header))
            val width = headerIn.readInt(); val height = headerIn.readInt()
            require(width in 2..4096 && height in 2..4096) { "Resolução inválida: ${width}x${height}" }
            val csd0Size = headerIn.readInt(); require(csd0Size in 1..65536) { "SPS/PPS ausente" }
            val csd0 = ByteArray(csd0Size); headerIn.readFully(csd0)
            val csd1Size = headerIn.readInt(); require(csd1Size in 0..65536) { "Cabeçalho H.264 inválido" }
            val csd1 = if (csd1Size > 0) ByteArray(csd1Size).also { headerIn.readFully(it) } else null
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
            format.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(csd0))
            if (csd1 != null) format.setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(csd1))
            val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            decoder = codec; codec.configure(format, surface, null, 0); codec.start()
            runOnUiThread { status.text = "ESPELHANDO • ${width}×${height}" }
            val info = MediaCodec.BufferInfo()
            while (running) {
                val packet = readEncrypted(input, key, noncePrefix, expectedCounter++)
                val frameIn = DataInputStream(ByteArrayInputStream(packet))
                val pts = frameIn.readLong()
                frameIn.readInt() // Encoder flags are metadata, not decoder input flags.
                val size = frameIn.readInt()
                if (size !in 1..8_000_000) throw IllegalStateException("Quadro inválido")
                val bytes = ByteArray(size); frameIn.readFully(bytes)
                val index = codec.dequeueInputBuffer(10000)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index) ?: throw IllegalStateException("Buffer indisponível")
                    buffer.clear()
                    if (size > buffer.remaining()) throw IllegalStateException("Quadro maior que o buffer do decodificador")
                    buffer.put(bytes)
                    codec.queueInputBuffer(index, 0, size, pts, 0)
                }
                var outIndex = codec.dequeueOutputBuffer(info, 0)
                while (outIndex >= 0) {
                    codec.releaseOutputBuffer(outIndex, true)
                    outIndex = codec.dequeueOutputBuffer(info, 0)
                }
            }
        } catch (e: Exception) {
            if (running) runOnUiThread { status.text = "Falha: ${e.message ?: e.javaClass.simpleName} • PIN $pairingPin" }
        } finally {
            try { decoder?.stop() } catch (_: Exception) {}; try { decoder?.release() } catch (_: Exception) {}
            decoder = null; try { client?.close() } catch (_: Exception) {}; try { server?.close() } catch (_: Exception) {}
        }
    }

    private fun readEncrypted(input: DataInputStream, key: SecretKey, prefix: ByteArray, expected: Long): ByteArray {
        val size = input.readInt()
        if (size !in 16..8_100_000) throw IllegalStateException("Pacote criptografado inválido: $size")
        val counter = input.readLong()
        if (counter != expected) throw SecurityException("Sequência criptografada inválida")
        val encrypted = ByteArray(size); input.readFully(encrypted)
        return StreamCrypto.decrypt(key, prefix, counter, encrypted)
    }

    private fun stopReceiver() {
        running = false
        try { discoverySocket?.close() } catch (_: Exception) {}
        try { client?.close() } catch (_: Exception) {}; try { server?.close() } catch (_: Exception) {}
        try { decoder?.stop() } catch (_: Exception) {}; try { decoder?.release() } catch (_: Exception) {}
        decoder = null
    }
    override fun onDestroy() { stopReceiver(); super.onDestroy() }
}
