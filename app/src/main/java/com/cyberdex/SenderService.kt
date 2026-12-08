package com.cyberdex

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import javax.crypto.SecretKey
import kotlin.concurrent.thread

class SenderService : Service() {
    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        const val EXTRA_HOST = "receiver_host"
        const val EXTRA_PIN = "pairing_pin"
        const val EXTRA_BITRATE = "video_bitrate"
        const val EXTRA_MAX_WIDTH = "max_width"
        const val EXTRA_FPS = "video_fps"
        const val MAGIC = 0x43584458
        private const val PORT = 5000
        private const val CHANNEL = "cyberdex_stream"
    }
    @Volatile private var running = true
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var encoder: MediaCodec? = null
    private var socket: Socket? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(CHANNEL, "cyberDEX", NotificationManager.IMPORTANCE_LOW))
    }

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val note = notification("Conectando ao receptor…")
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(7, note)
        try {
            val power = getSystemService(POWER_SERVICE) as PowerManager
            if (cpuWakeLock?.isHeld != true) {
                cpuWakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cyberDEX:ScreenStream")
                    .apply { setReferenceCounted(false); acquire(12L * 60L * 60L * 1000L) }
            }
        } catch (_: Exception) {}
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
            else intent?.getParcelableExtra(EXTRA_DATA)
        val host = intent?.getStringExtra(EXTRA_HOST)?.trim().orEmpty()
        val pin = intent?.getStringExtra(EXTRA_PIN).orEmpty()
        val bitrate = intent?.getIntExtra(EXTRA_BITRATE, 1_200_000) ?: 1_200_000
        val maxWidth = intent?.getIntExtra(EXTRA_MAX_WIDTH, 960) ?: 960
        val fps = intent?.getIntExtra(EXTRA_FPS, 24) ?: 24
        if (data == null || host.isBlank() || pin.length != 6 || pin.any { !it.isDigit() }) {
            updateNotification("Dados de conexão inválidos"); stopStreaming(); return START_NOT_STICKY
        }
        running = true
        thread(name = "cyberdex-encoder") { stream(resultCode, data, host, pin, bitrate, maxWidth, fps) }
        return START_NOT_STICKY
    }

    private fun notification(message: String): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return b.setContentTitle("cyberDEX").setContentText(message)
            .setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).build()
    }
    private fun writeEncrypted(out: DataOutputStream, key: SecretKey, prefix: ByteArray, counter: Long, clear: ByteArray) {
        val encrypted = StreamCrypto.encrypt(key, prefix, counter, clear)
        out.writeInt(encrypted.size); out.writeLong(counter); out.write(encrypted); out.flush()
    }

    private fun stream(resultCode: Int, data: Intent, host: String, pin: String, targetBitrate: Int, maxWidth: Int, fps: Int) {
        try {
            updateNotification("Conectando em $host:$PORT")
            var activeSocket: Socket? = null
            var lastConnectError: Exception? = null
            for (attempt in 1..5) {
                val candidate = Socket()
                try {
                    candidate.tcpNoDelay = true
                    candidate.keepAlive = true
                    candidate.sendBufferSize = 256 * 1024
                    candidate.receiveBufferSize = 256 * 1024
                    updateNotification("Conectando ao receptor • tentativa $attempt/5")
                    candidate.connect(InetSocketAddress(host, PORT), 5000)
                    activeSocket = candidate
                    socket = candidate
                    break
                } catch (e: Exception) {
                    lastConnectError = e
                    try { candidate.close() } catch (_: Exception) {}
                    if (attempt < 5) Thread.sleep(900)
                }
            }
            val connected = activeSocket ?: throw java.io.IOException(
                "Não conectou em $host:$PORT: ${lastConnectError?.message ?: "sem resposta"}"
            )
            connected.soTimeout = 20000
            val out = DataOutputStream(connected.getOutputStream()); val input = DataInputStream(connected.getInputStream())
            out.writeInt(MAGIC); out.flush()
            updateNotification("Servidor encontrado • autenticando PIN")
            val salt = ByteArray(16); input.readFully(salt)
            val key = StreamCrypto.deriveKey(pin, salt)
            out.write(StreamCrypto.proof(key)); out.flush()
            if (input.readInt() != 1) throw SecurityException("PIN incorreto no receptor")
            val noncePrefix = ByteArray(4).also { SecureRandom().nextBytes(it) }
            out.write(noncePrefix); out.flush(); connected.soTimeout = 0
            var counter = 0L
            updateNotification("Pareado • iniciando captura")
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data) ?: throw IllegalStateException("Android recusou a captura")
            projectionCallback = object : MediaProjection.Callback() {
                override fun onStop() { running = false; updateNotification("Captura encerrada"); stopStreaming() }
            }
            projection?.registerCallback(projectionCallback!!, Handler(Looper.getMainLooper()))
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) throw IllegalStateException("Resolução inválida")
            val scale = minOf(1f, maxWidth.toFloat() / metrics.widthPixels.toFloat())
            val width = maxOf(2, (metrics.widthPixels * scale).toInt() / 2 * 2)
            val height = maxOf(2, (metrics.heightPixels * scale).toInt() / 2 * 2)
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            format.setInteger(MediaFormat.KEY_BIT_RATE, targetBitrate)
            format.setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC); encoder = codec
            try {
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            } catch (first: Exception) {
                val fallback = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
                fallback.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                fallback.setInteger(MediaFormat.KEY_BIT_RATE, targetBitrate)
                fallback.setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                fallback.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                codec.configure(fallback, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            val surface = codec.createInputSurface(); codec.start()
            try {
                codec.setParameters(Bundle().apply {
                    putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
                })
            } catch (_: Exception) {}
            virtualDisplay = projection?.createVirtualDisplay("cyberDEX", width, height, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null)
                ?: throw IllegalStateException("Não foi possível criar a tela virtual")
            val info = MediaCodec.BufferInfo()
            var headerSent = false
            var currentBitrate = targetBitrate
            var slowWrites = 0
            var fastWrites = 0
            var lastAdjustment = SystemClock.elapsedRealtime()
            val accessUnit = ByteArrayOutputStream()
            var accessUnitPts = 0L
            var accessUnitFlags = 0
            updateNotification("Capturando • ${width}×${height} • $fps FPS")
            while (running) {
                val index = codec.dequeueOutputBuffer(info, 10000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val of = codec.outputFormat
                    val csd0 = of.getByteBuffer("csd-0")?.duplicate() ?: throw IllegalStateException("Codificador sem SPS/PPS")
                    val csd1 = of.getByteBuffer("csd-1")?.duplicate()
                    val a = ByteArray(csd0.remaining()); csd0.get(a)
                    val b = if (csd1 != null) ByteArray(csd1.remaining()).also { csd1.get(it) } else ByteArray(0)
                    val header = ByteArrayOutputStream().also { bytes ->
                        DataOutputStream(bytes).use { h ->
                            h.writeInt(width); h.writeInt(height); h.writeInt(a.size); h.write(a)
                            h.writeInt(b.size); if (b.isNotEmpty()) h.write(b)
                        }
                    }.toByteArray()
                    writeEncrypted(out, key, noncePrefix, counter++, header)
                    headerSent = true
                    updateNotification("Vídeo ativo • adaptando bitrate")
                } else if (index >= 0) {
                    try {
                        val buffer = codec.getOutputBuffer(index)
                        if (buffer != null && info.size > 0 && headerSent &&
                            (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            val bytes = ByteArray(info.size)
                            buffer.position(info.offset); buffer.limit(info.offset + info.size); buffer.get(bytes)
                            if (accessUnit.size() == 0) {
                                accessUnitPts = info.presentationTimeUs
                                accessUnitFlags = info.flags
                            } else {
                                accessUnitFlags = accessUnitFlags or info.flags
                            }
                            accessUnit.write(bytes)
                            val isPartial = (info.flags and MediaCodec.BUFFER_FLAG_PARTIAL_FRAME) != 0
                            if (isPartial) continue
                            val completeFrame = accessUnit.toByteArray()
                            accessUnit.reset()
                            val frame = ByteArrayOutputStream().also { packet ->
                                DataOutputStream(packet).use { d ->
                                    d.writeLong(accessUnitPts); d.writeInt(accessUnitFlags and MediaCodec.BUFFER_FLAG_PARTIAL_FRAME.inv()); d.writeInt(completeFrame.size); d.write(completeFrame)
                                }
                            }.toByteArray()
                            val before = SystemClock.elapsedRealtime()
                            writeEncrypted(out, key, noncePrefix, counter++, frame)
                            val elapsed = SystemClock.elapsedRealtime() - before
                            if (elapsed > 120) slowWrites++ else if (elapsed < 35) fastWrites++
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastAdjustment >= 2000) {
                                val next = when {
                                    slowWrites >= 3 -> (currentBitrate * 0.80f).toInt().coerceAtLeast((targetBitrate / 3).coerceAtLeast(180_000))
                                    fastWrites >= 10 -> (currentBitrate * 1.10f).toInt().coerceAtMost(targetBitrate)
                                    else -> currentBitrate
                                }
                                if (next != currentBitrate) {
                                    currentBitrate = next
                                    try { codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, currentBitrate) }) } catch (_: Exception) {}
                                    updateNotification("Bitrate adaptativo • ${currentBitrate / 1000} kbps")
                                }
                                slowWrites = 0; fastWrites = 0; lastAdjustment = now
                            }
                        }
                    } finally { codec.releaseOutputBuffer(index, false) }
                }
            }
        } catch (e: Exception) {
            updateNotification("Falha: ${e.message ?: e.javaClass.simpleName}")
        } finally { stopStreaming() }
    }

    private fun updateNotification(message: String) {
        try { (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(7, notification(message)) } catch (_: Exception) {}
    }
    private fun stopStreaming() {
        if (!running && projection == null && encoder == null && socket == null) return
        running = false
        try { virtualDisplay?.release() } catch (_: Exception) {}; virtualDisplay = null
        try { encoder?.stop() } catch (_: Exception) {}; try { encoder?.release() } catch (_: Exception) {}; encoder = null
        try { projectionCallback?.let { projection?.unregisterCallback(it) } } catch (_: Exception) {}; projectionCallback = null
        try { projection?.stop() } catch (_: Exception) {}; projection = null
        try { socket?.close() } catch (_: Exception) {}; socket = null
        try { cpuWakeLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}; cpuWakeLock = null
        try { stopForeground(true) } catch (_: Exception) {}; stopSelf()
    }
    override fun onDestroy() { stopStreaming(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
