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
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import javax.crypto.SecretKey
import kotlin.concurrent.thread

class ReceiverActivity : Activity(), SurfaceHolder.Callback {
    private lateinit var status: TextView
    private lateinit var surfaceView: SurfaceView
    @Volatile private var running = true
    @Volatile private var server: ServerSocket? = null
    @Volatile private var client: Socket? = null
    private var decoder: MediaCodec? = null
    private val pairingPin = "%06d".format(SecureRandom().nextInt(1_000_000))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(16,16,16,16); setBackgroundColor(Color.BLACK)
        }
        status = TextView(this).apply {
            text = "cyberDEX • RECEPTOR\nCódigo: $pairingPin\nPreparando…"; textSize = 16f
            gravity = Gravity.CENTER; setTextColor(Color.rgb(0,207,255))
        }
        root.addView(status, LinearLayout.LayoutParams(-1,76))
        surfaceView = SurfaceView(this)
        root.addView(surfaceView, LinearLayout.LayoutParams(-1,0,1f))
        root.addView(Button(this).apply {
            text = "Parar receptor"; isAllCaps = false
            setOnClickListener { stopReceiver(); finish() }
        }, LinearLayout.LayoutParams(-1,48))
        setContentView(root)
        surfaceView.holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        status.text = "Aguardando transmissor…\nIP: ${localIp()}  •  Porta: 5000\nCódigo: $pairingPin"
        thread(name = "cyberdex-server") { listen(holder.surface) }
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
    override fun surfaceDestroyed(holder: SurfaceHolder) { stopReceiver() }

    private fun localIp(): String {
        return try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val net = interfaces.nextElement()
                if (net.name.startsWith("wlan") || net.name.startsWith("wifi") || net.name.startsWith("ap")) {
                    val addresses = net.inetAddresses
                    while (addresses.hasMoreElements()) {
                        val a = addresses.nextElement()
                        if (!a.isLoopbackAddress && a is java.net.Inet4Address) return a.hostAddress ?: "?"
                    }
                }
            }
            "Verifique o Wi-Fi"
        } catch (_: Exception) { "Verifique o Wi-Fi" }
    }

    private fun listen(surface: Surface) {
        try {
            val s = ServerSocket(5000)
            server = s
            val socket = s.accept()
            client = socket
            socket.tcpNoDelay = true
            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())
            if (input.readInt() != SenderService.MAGIC) throw IllegalStateException("Protocolo incompatível")
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            output.write(salt); output.flush()
            val key = StreamCrypto.deriveKey(pairingPin, salt)
            val proof = ByteArray(32); input.readFully(proof)
            val authenticated = StreamCrypto.proofMatches(key, proof)
            output.writeInt(if (authenticated) 1 else 0); output.flush()
            if (!authenticated) throw SecurityException("Código de pareamento incorreto")
            val noncePrefix = ByteArray(4); input.readFully(noncePrefix)
            var expectedCounter = 0L
            val header = readEncrypted(input, key, noncePrefix, expectedCounter++)
            val headerIn = DataInputStream(ByteArrayInputStream(header))
            val width = headerIn.readInt()
            val height = headerIn.readInt()
            val csd0 = ByteArray(headerIn.readInt().also { require(it in 1..65536) })
            headerIn.readFully(csd0)
            val csd1Size = headerIn.readInt()
            val csd1 = if (csd1Size > 0) ByteArray(csd1Size).also { headerIn.readFully(it) } else null
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
            format.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(csd0))
            if (csd1 != null) format.setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(csd1))
            val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            decoder = codec
            codec.configure(format, surface, null, 0)
            codec.start()
            runOnUiThread { status.text = "Pareado • vídeo criptografado\n${width}×${height}" }
            val info = MediaCodec.BufferInfo()
            while (running) {
                val packet = readEncrypted(input, key, noncePrefix, expectedCounter++)
                val frameIn = DataInputStream(ByteArrayInputStream(packet))
                val pts = frameIn.readLong()
                val flags = frameIn.readInt()
                val size = frameIn.readInt()
                if (size !in 1..8_000_000) throw IllegalStateException("Quadro inválido")
                val bytes = ByteArray(size); frameIn.readFully(bytes)
                val index = codec.dequeueInputBuffer(50_000)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index) ?: continue
                    buffer.clear()
                    if (size <= buffer.remaining()) {
                        buffer.put(bytes)
                        codec.queueInputBuffer(index, 0, size, pts, flags)
                    } else codec.queueInputBuffer(index, 0, 0, pts, 0)
                }
                var out = codec.dequeueOutputBuffer(info, 0)
                while (out >= 0) {
                    codec.releaseOutputBuffer(out, true)
                    out = codec.dequeueOutputBuffer(info, 0)
                }
            }
        } catch (e: Exception) {
            if (running) runOnUiThread { status.text = "Falha: ${e.message ?: "conexão encerrada"}\nCódigo: $pairingPin" }
        } finally {
            try { decoder?.stop() } catch (_: Exception) {}
            try { decoder?.release() } catch (_: Exception) {}
            decoder = null
            try { client?.close() } catch (_: Exception) {}
            try { server?.close() } catch (_: Exception) {}
        }
    }

    private fun readEncrypted(input: DataInputStream, key: SecretKey, prefix: ByteArray, expected: Long): ByteArray {
        val size = input.readInt()
        if (size !in 16..8_100_000) throw IllegalStateException("Pacote criptografado inválido")
        val counter = input.readLong()
        if (counter != expected) throw SecurityException("Sequência inválida")
        val encrypted = ByteArray(size); input.readFully(encrypted)
        return StreamCrypto.decrypt(key, prefix, counter, encrypted)
    }

    private fun stopReceiver() {
        running = false
        try { client?.close() } catch (_: Exception) {}
        try { server?.close() } catch (_: Exception) {}
        try { decoder?.stop() } catch (_: Exception) {}
        try { decoder?.release() } catch (_: Exception) {}
        decoder = null
    }
    override fun onDestroy() { stopReceiver(); super.onDestroy() }
}
