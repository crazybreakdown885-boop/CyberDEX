package com.cyberdex

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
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
        const val MAGIC = 0x43584458
        private const val PORT = 5000
        private const val CHANNEL = "cyberdex_stream"
    }
    @Volatile private var running = true
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var encoder: MediaCodec? = null
    private var socket: Socket? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(NotificationChannel(CHANNEL, "cyberDEX", NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(7, notification("Conectando ao receptor…"))
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        val host = intent?.getStringExtra(EXTRA_HOST) ?: ""
        val pin = intent?.getStringExtra(EXTRA_PIN) ?: ""
        if (data == null || host.isBlank() || pin.length != 6) { stopSelf(); return START_NOT_STICKY }
        thread(name = "cyberdex-encoder") { stream(resultCode, data, host, pin) }
        return START_NOT_STICKY
    }

    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder.setContentTitle("cyberDEX").setContentText(message)
            .setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).build()
    }

    private fun writeEncrypted(out: DataOutputStream, key: SecretKey, prefix: ByteArray, counter: Long, clear: ByteArray) {
        val encrypted = StreamCrypto.encrypt(key, prefix, counter, clear)
        out.writeInt(encrypted.size); out.writeLong(counter); out.write(encrypted); out.flush()
    }

    private fun stream(resultCode: Int, data: Intent, host: String, pin: String) {
        try {
            val s = Socket()
            socket = s
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(host, PORT), 10_000)
            val out = DataOutputStream(s.getOutputStream())
            val input = DataInputStream(s.getInputStream())
            out.writeInt(MAGIC); out.flush()
            val salt = ByteArray(16); input.readFully(salt)
            val key = StreamCrypto.deriveKey(pin, salt)
            out.write(StreamCrypto.proof(key)); out.flush()
            if (input.readInt() != 1) throw SecurityException("Código de pareamento incorreto")
            val noncePrefix = ByteArray(4).also { SecureRandom().nextBytes(it) }
            out.write(noncePrefix); out.flush()
            var counter = 0L

            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val scale = minOf(1f, 1280f / metrics.widthPixels.toFloat())
            val width = ((metrics.widthPixels * scale).toInt() / 2) * 2
            val height = ((metrics.heightPixels * scale).toInt() / 2) * 2
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            format.setInteger(MediaFormat.KEY_BIT_RATE, 2_000_000)
            format.setInteger(MediaFormat.KEY_FRAME_RATE, 30)
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder = codec
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()
            virtualDisplay = projection?.createVirtualDisplay(
                "cyberDEX", width, height, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null
            )
            val info = MediaCodec.BufferInfo()
            var headerSent = false
            while (running) {
                val index = codec.dequeueOutputBuffer(info, 10_000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outputFormat = codec.outputFormat
                    val csd0 = outputFormat.getByteBuffer("csd-0") ?: throw IllegalStateException("Codec sem SPS")
                    val csd1 = outputFormat.getByteBuffer("csd-1")
                    val a = ByteArray(csd0.remaining()); csd0.get(a)
                    val b = if (csd1 != null) ByteArray(csd1.remaining()).also { csd1.get(it) } else ByteArray(0)
                    val headerBytes = ByteArrayOutputStream().also { bytes ->
                        DataOutputStream(bytes).use { h ->
                            h.writeInt(width); h.writeInt(height)
                            h.writeInt(a.size); h.write(a)
                            h.writeInt(b.size); if (b.isNotEmpty()) h.write(b)
                        }
                    }.toByteArray()
                    writeEncrypted(out, key, noncePrefix, counter++, headerBytes)
                    headerSent = true
                    updateNotification("Transmitindo • ${width}×${height}")
                } else if (index >= 0) {
                    val buffer = codec.getOutputBuffer(index)
                    if (buffer != null && info.size > 0 && headerSent &&
                        (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        val bytes = ByteArray(info.size)
                        buffer.position(info.offset); buffer.limit(info.offset + info.size); buffer.get(bytes)
                        val frameBytes = ByteArrayOutputStream().also { packet ->
                            DataOutputStream(packet).use { frame ->
                                frame.writeLong(info.presentationTimeUs)
                                frame.writeInt(info.flags)
                                frame.writeInt(bytes.size)
                                frame.write(bytes)
                            }
                        }.toByteArray()
                        writeEncrypted(out, key, noncePrefix, counter++, frameBytes)
                    }
                    codec.releaseOutputBuffer(index, false)
                }
            }
        } catch (e: Exception) {
            updateNotification("Transmissão encerrada: ${e.message ?: "erro"}")
        } finally {
            stopStreaming()
        }
    }

    private fun updateNotification(text: String) {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(7, notification(text))
    }
    private fun stopStreaming() {
        running = false
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { encoder?.stop() } catch (_: Exception) {}
        try { encoder?.release() } catch (_: Exception) {}
        encoder = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        try { socket?.close() } catch (_: Exception) {}
        socket = null
        stopForeground(true)
        stopSelf()
    }
    override fun onDestroy() { stopStreaming(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
