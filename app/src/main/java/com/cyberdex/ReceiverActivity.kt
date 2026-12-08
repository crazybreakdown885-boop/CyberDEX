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
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class ReceiverActivity : Activity(), SurfaceHolder.Callback {
    private lateinit var status: TextView
    private lateinit var surfaceView: SurfaceView
    @Volatile private var running = true
    @Volatile private var server: ServerSocket? = null
    @Volatile private var client: Socket? = null
    private var decoder: MediaCodec? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(16,16,16,16); setBackgroundColor(Color.BLACK)
        }
        status = TextView(this).apply {
            text = "cyberDEX • RECEPTOR\nPreparando conexão…"; textSize = 16f
            gravity = Gravity.CENTER; setTextColor(Color.rgb(0,207,255))
        }
        root.addView(status, LinearLayout.LayoutParams(-1,56))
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
        status.text = "Aguardando transmissor…\nIP: ${localIp()}  •  Porta: 5000"
        thread(name = "cyberdex-server") { listen(holder.surface) }
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
    override fun surfaceDestroyed(holder: SurfaceHolder) { stopReceiver() }

    private fun localIp(): String {
        return try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val addresses = interfaces.nextElement().inetAddresses
                while (addresses.hasMoreElements()) {
                    val a = addresses.nextElement()
                    if (!a.isLoopbackAddress && a is java.net.Inet4Address) return a.hostAddress ?: "?"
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
            output.writeInt(SenderService.MAGIC)
            val width = input.readInt()
            val height = input.readInt()
            val csd0 = ByteArray(input.readInt().also { require(it in 1..65536) })
            input.readFully(csd0)
            val csd1Size = input.readInt()
            val csd1 = if (csd1Size > 0) ByteArray(csd1Size).also { input.readFully(it) } else null
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
            format.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(csd0))
            if (csd1 != null) format.setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(csd1))
            val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            decoder = codec
            codec.configure(format, surface, null, 0)
            codec.start()
            runOnUiThread { status.text = "Recebendo vídeo • ${width}×${height}" }
            val info = MediaCodec.BufferInfo()
            while (running) {
                val size = input.readInt()
                if (size == -1) break
                if (size !in 1..8_000_000) throw IllegalStateException("Pacote inválido")
                val pts = input.readLong()
                val flags = input.readInt()
                val bytes = ByteArray(size)
                input.readFully(bytes)
                var index = codec.dequeueInputBuffer(10_000)
                if (index < 0) {
                    index = codec.dequeueInputBuffer(50_000)
                }
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index) ?: continue
                    buffer.clear()
                    if (size > buffer.remaining()) continue
                    buffer.put(bytes)
                    codec.queueInputBuffer(index, 0, size, pts, flags)
                }
                var out = codec.dequeueOutputBuffer(info, 0)
                while (out >= 0) {
                    codec.releaseOutputBuffer(out, true)
                    out = codec.dequeueOutputBuffer(info, 0)
                }
            }
        } catch (e: Exception) {
            if (running) runOnUiThread { status.text = "Falha: ${e.message ?: "conexão encerrada"}" }
        } finally {
            try { decoder?.stop() } catch (_: Exception) {}
            try { decoder?.release() } catch (_: Exception) {}
            decoder = null
            try { client?.close() } catch (_: Exception) {}
            try { server?.close() } catch (_: Exception) {}
        }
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
