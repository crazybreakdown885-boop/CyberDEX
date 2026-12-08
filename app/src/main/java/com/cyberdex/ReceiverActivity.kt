package com.cyberdex

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.view.Gravity
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.*
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaCodecList
import android.content.pm.ApplicationInfo
import android.graphics.drawable.GradientDrawable
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.net.ServerSocket
import java.net.Socket
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.security.SecureRandom
import javax.crypto.SecretKey
import kotlin.concurrent.thread

class ReceiverActivity : Activity(), SurfaceHolder.Callback {
    private lateinit var status: TextView
    private lateinit var videoView: SurfaceView
    private lateinit var panel: LinearLayout
    private lateinit var addressLabel: TextView
    private lateinit var transportSpinner: Spinner
    @Volatile private var running = true
    @Volatile private var server: ServerSocket? = null
    @Volatile private var client: Socket? = null
    @Volatile private var activeSurface: Surface? = null
    @Volatile private var serverThreadStarted = false
    @Volatile private var decoder: MediaCodec? = null
    private var discoverySocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var connected = false
    private var selectedTransport = "Automático"
    private val pairingPin = "%06d".format(SecureRandom().nextInt(1_000_000))
    private var currentAddresses: List<Pair<String,String>> = emptyList()
    private lateinit var desktopBar: LinearLayout
    private lateinit var appDrawer: LinearLayout
    private lateinit var splashLogo: ImageView
    private var desktopBarVisible = true

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun immersive() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        immersive()
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val video = SurfaceView(this).apply { setBackgroundColor(Color.BLACK); isClickable = true }
        videoView = video
        root.addView(video, FrameLayout.LayoutParams(-1, -1))
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(9, 18, 27)); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(0, 130, 165))
            }
            elevation = dp(8).toFloat()
        }
        panel.addView(TextView(this).apply {
            text = "cyberDEX  /  RECEPTOR"; textSize = 17f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        panel.addView(TextView(this).apply {
            text = "CÓDIGO DE PAREAMENTO"; textSize = 10f; setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0)
        })
        panel.addView(TextView(this).apply {
            text = pairingPin; textSize = 30f; typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.rgb(0,210,255)); gravity = Gravity.CENTER
        })
        panel.addView(TextView(this).apply {
            text = "TRANSPORTE"; textSize = 10f; setTextColor(Color.rgb(0,210,255))
            setPadding(0, dp(8), 0, dp(2))
        })
        transportSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@ReceiverActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Automático • todas as redes", "Wi-Fi / rede local", "USB / RNDIS"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedTransport = when(position) { 1 -> "Wi-Fi"; 2 -> "USB/RNDIS"; else -> "Automático" }
                    refreshAddresses()
                }
            }
        }
        panel.addView(transportSpinner, LinearLayout.LayoutParams(-1, dp(46)))
        addressLabel = TextView(this).apply {
            textSize = 11f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(5))
        }
        panel.addView(addressLabel)
        status = TextView(this).apply {
            text = "Iniciando receptor…"; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(0,210,255)); setPadding(0, dp(5), 0, dp(8))
        }
        panel.addView(status)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        actions.addView(Button(this).apply {
            text = "Copiar IP"; isAllCaps = false
            setOnClickListener {
                val address = filteredAddresses().firstOrNull()?.second
                if (address != null) {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("IP cyberDEX", address))
                    Toast.makeText(this@ReceiverActivity, "IP copiado: $address", Toast.LENGTH_SHORT).show()
                } else Toast.makeText(this@ReceiverActivity, "Nenhum IP desse tipo disponível", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(Button(this).apply {
            text = "Parar"; isAllCaps = false
            setOnClickListener { stopReceiver(); finish() }
        }, LinearLayout.LayoutParams(0, dp(46), 1f))
        panel.addView(actions)
        val panelParams = FrameLayout.LayoutParams(-1, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            setMargins(dp(12), dp(12), dp(12), dp(12))
        }
        root.addView(panel, panelParams)
        buildDesktopShell(root)
        splashLogo = ImageView(this).apply {
            setImageResource(R.drawable.tux_logo)
            contentDescription = "cyberDEX"
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0.92f
        }
        root.addView(splashLogo, FrameLayout.LayoutParams(dp(116), dp(116), Gravity.CENTER))
        root.postDelayed({ fadeSplash() }, 1600L)
        video.setOnClickListener {
            if (connected) {
                val show = panel.visibility != View.VISIBLE
                panel.visibility = if (show) View.VISIBLE else View.GONE
                desktopBar.visibility = if (show) View.VISIBLE else View.GONE
                if (!show) appDrawer.visibility = View.GONE
            }
        }
        setContentView(root)
        video.holder.addCallback(this)
        acquireMulticastLock()
        startDiscovery()
        refreshAddresses()
    }


    private fun fadeSplash() {
        if (!::splashLogo.isInitialized) return
        splashLogo.animate().alpha(0f).setDuration(1100L).withEndAction {
            splashLogo.visibility = View.GONE
        }.start()
    }

    private fun showConnectionSplash() {
        if (!::splashLogo.isInitialized) return
        splashLogo.animate().cancel()
        splashLogo.visibility = View.VISIBLE
        splashLogo.alpha = 0.92f
        splashLogo.postDelayed({ fadeSplash() }, 700L)
    }

    private fun buildDesktopShell(root: FrameLayout) {
        desktopBar = LinearLayout(this).apply {
            visibility = View.GONE
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.rgb(10, 18, 29))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(0, 150, 190))
            }
            elevation = dp(12).toFloat()
        }
        fun dockButton(label: String, action: () -> Unit): TextView =
            TextView(this).apply {
                text = label
                textSize = 12f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { action() }
            }
        val brand = TextView(this).apply {
            text = "cyberDEX"
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(0, 210, 255))
            gravity = Gravity.CENTER
            setPadding(dp(7), 0, dp(8), 0)
        }
        desktopBar.addView(brand, LinearLayout.LayoutParams(0, -1, 1f))
        desktopBar.addView(dockButton("APPS") {
            appDrawer.visibility = if (appDrawer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        })
        desktopBar.addView(dockButton("CONEXÃO") {
            panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        })
        desktopBar.addView(dockButton("MONITOR") {
            desktopBarVisible = !desktopBarVisible
            desktopBar.visibility = if (desktopBarVisible) View.VISIBLE else View.GONE
            appDrawer.visibility = View.GONE
        })
        root.addView(desktopBar, FrameLayout.LayoutParams(-1, dp(58), Gravity.BOTTOM).apply {
            setMargins(dp(8), 0, dp(8), dp(8))
        })

        appDrawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.rgb(12, 21, 33))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(0, 150, 190))
            }
            elevation = dp(16).toFloat()
        }
        appDrawer.addView(TextView(this).apply {
            text = "APLICATIVOS"
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(0, 210, 255))
            setPadding(0, 0, 0, dp(8))
        })
        val grid = android.widget.GridLayout(this).apply { columnCount = 4 }
        val apps = try {
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
                .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }
        } catch (_: Exception) { emptyList<ApplicationInfo>() }
        for (app in apps) {
            val launch = packageManager.getLaunchIntentForPackage(app.packageName) ?: continue
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(5), dp(3), dp(5))
                isClickable = true
                setOnClickListener {
                    try { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    catch (e: Exception) { Toast.makeText(this@ReceiverActivity, "Não foi possível abrir o app: ${e.message}", Toast.LENGTH_SHORT).show() }
                    appDrawer.visibility = View.GONE
                }
            }
            tile.addView(ImageView(this).apply {
                try { setImageDrawable(packageManager.getApplicationIcon(app)) } catch (_: Exception) {}
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(dp(38), dp(38)))
            tile.addView(TextView(this).apply {
                text = packageManager.getApplicationLabel(app).toString()
                textSize = 9f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(-1, dp(32)))
            val params = android.widget.GridLayout.LayoutParams().apply {
                width = 0
                height = dp(78)
                columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            grid.addView(tile, params)
        }
        if (apps.isEmpty()) {
            grid.addView(TextView(this).apply {
                text = "Nenhum aplicativo com ícone de inicialização foi encontrado."
                setTextColor(Color.LTGRAY)
                textSize = 12f
            })
        }
        appDrawer.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(grid)
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(appDrawer, FrameLayout.LayoutParams(-1, dp(390), Gravity.BOTTOM).apply {
            setMargins(dp(8), 0, dp(8), dp(72))
        })
        appDrawer.visibility = View.GONE
    }

    private fun allAddresses(): List<Pair<String,String>> {
        val result = mutableListOf<Pair<String,String>>()
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val net = interfaces.nextElement()
                if (!net.isUp || net.isLoopback) continue
                val addresses = net.inetAddresses
                while (addresses.hasMoreElements()) {
                    val a = addresses.nextElement()
                    if (!a.isLoopbackAddress && a is java.net.Inet4Address &&
                        !a.hostAddress.orEmpty().startsWith("169.254.")) {
                        val n = net.name.lowercase()
                        val kind = if (n.contains("rndis") || n.contains("usb") || n.startsWith("eth")) "USB/RNDIS" else "Wi-Fi"
                        result.add(kind to (a.hostAddress ?: ""))
                    }
                }
            }
        } catch (_: Exception) {}
        return result.distinct()
    }

    private fun filteredAddresses(): List<Pair<String,String>> = when(selectedTransport) {
        "Wi-Fi" -> currentAddresses.filter { it.first == "Wi-Fi" }
        "USB/RNDIS" -> currentAddresses.filter { it.first == "USB/RNDIS" }
        else -> currentAddresses
    }

    private fun refreshAddresses() {
        currentAddresses = allAddresses()
        val shown = filteredAddresses()
        val detail = if (shown.isEmpty()) {
            if (selectedTransport == "USB/RNDIS") "USB/RNDIS não detectado. Confira tethering USB, cabo e papéis host/device."
            else "Nenhum IP disponível para esse transporte."
        } else shown.joinToString("\n") { "${it.first}: ${it.second}" }
        if (::addressLabel.isInitialized) addressLabel.text = detail
    }

    private fun updateStatus(message: String) {
        runOnUiThread {
            if (!running) return@runOnUiThread
            status.text = message
            if (connected) {
                panel.visibility = View.GONE
                desktopBar.visibility = View.GONE
                appDrawer.visibility = View.GONE
            } else {
                panel.visibility = View.VISIBLE
                desktopBar.visibility = View.GONE
                appDrawer.visibility = View.GONE
            }
        }
    }

    private fun acquireMulticastLock() {
        try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicastLock = wifi.createMulticastLock("cyberDEX-discovery").apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) {}
    }

    private fun startDiscovery() {
        thread(name = "cyberdex-discovery") {
            try {
                val ds = DatagramSocket(null)
                discoverySocket = ds; ds.reuseAddress = true; ds.broadcast = true
                ds.bind(java.net.InetSocketAddress(5001)); ds.soTimeout = 1000
                val buffer = ByteArray(256)
                while (running) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size); ds.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        if (msg == "CYBERDEX_DISCOVER_V1") {
                            val reply = "CYBERDEX_HERE_V1|$pairingPin|5000".toByteArray(Charsets.UTF_8)
                            ds.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                        }
                    } catch (_: java.net.SocketTimeoutException) {}
                }
            } catch (e: Exception) {
                if (running) updateStatus("Busca automática indisponível: ${e.message}")
            } finally { try { discoverySocket?.close() } catch (_: Exception) {} }
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        activeSurface = holder.surface
        refreshAddresses()
        updateStatus("Aguardando transmissor • PIN $pairingPin")
        if (!serverThreadStarted) {
            serverThreadStarted = true
            thread(name = "cyberdex-server") { listen() }
        }
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        activeSurface = holder.surface
    }
    override fun surfaceDestroyed(holder: SurfaceHolder) {
        if (activeSurface === holder.surface) activeSurface = null
        try { client?.close() } catch (_: Exception) {}
        connected = false
        updateStatus("Tela recriando • aguardando superfície de vídeo")
    }

    private fun listen() {
        try {
            val s = ServerSocket()
            s.reuseAddress = true
            s.bind(java.net.InetSocketAddress(5000))
            s.soTimeout = 1000
            server = s
            while (running) {
                try {
                    val incoming = s.accept()
                    if (!running) { incoming.close(); break }
                    client = incoming
                    incoming.tcpNoDelay = true; incoming.keepAlive = true; incoming.soTimeout = 15000
                    try {
                        var targetSurface: Surface? = null
                        while (running && targetSurface == null) {
                            val candidate = activeSurface
                            if (candidate != null && candidate.isValid) targetSurface = candidate
                            else Thread.sleep(100)
                        }
                        if (!running) throw EOFException("Receptor encerrado")
                        handleClient(incoming, targetSurface ?: throw IllegalStateException("Superfície de vídeo indisponível"))
                    } catch (_: EOFException) {
                        connected = false
                        updateStatus("Conexão encerrada • aguardando reconexão")
                    } catch (e: Exception) {
                        connected = false
                        updateStatus("Falha na sessão: ${e.message ?: e.javaClass.simpleName} • aguardando")
                    } finally {
                        try { incoming.close() } catch (_: Exception) {}
                        client = null
                        releaseDecoder()
                    }
                    if (running) {
                        refreshAddresses()
                        updateStatus("Receptor pronto • aguardando nova conexão • PIN $pairingPin")
                    }
                } catch (_: java.net.SocketTimeoutException) {}
            }
        } catch (e: Exception) {
            if (running) updateStatus("Falha no servidor: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            try { server?.close() } catch (_: Exception) {}; server = null
            serverThreadStarted = false
        }
    }

    private fun handleClient(socket: Socket, surface: Surface) {
        val input = DataInputStream(socket.getInputStream())
        val output = java.io.DataOutputStream(socket.getOutputStream())
        if (input.readInt() != SenderService.MAGIC) throw IllegalStateException("Protocolo incompatível")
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
        updateStatus("Pareado • preparando vídeo…")
        val header = readEncrypted(input, key, noncePrefix, expectedCounter++)
        val headerIn = DataInputStream(ByteArrayInputStream(header))
        val width = headerIn.readInt(); val height = headerIn.readInt()
        require(width in 2..4096 && height in 2..4096) { "Resolução inválida: ${width}x${height}" }
        val csd0Size = headerIn.readInt(); require(csd0Size in 1..65536) { "SPS/PPS ausente" }
        val csd0 = ByteArray(csd0Size); headerIn.readFully(csd0)
        val csd1Size = headerIn.readInt(); require(csd1Size in 0..65536) { "Cabeçalho H.264 inválido" }
        val csd1 = if (csd1Size > 0) ByteArray(csd1Size).also { headerIn.readFully(it) } else null
        runOnUiThread {
            val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(1)
            val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1)
            val scale = minOf(screenW.toFloat() / width, screenH.toFloat() / height)
            val fitW = (width * scale).toInt().coerceAtLeast(1)
            val fitH = (height * scale).toInt().coerceAtLeast(1)
            videoView.layoutParams = FrameLayout.LayoutParams(fitW, fitH, Gravity.CENTER)
        }
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
        format.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(csd0))
        if (csd1 != null) format.setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(csd1))
        val codec = createAndStartDecoder(format, surface)
        decoder = codec
        connected = true
        showConnectionSplash()
        updateStatus("ESPELHANDO • ${width} × ${height}")
        val info = MediaCodec.BufferInfo()
        while (running && !socket.isClosed) {
            val packet = readEncrypted(input, key, noncePrefix, expectedCounter++)
            val frameIn = DataInputStream(ByteArrayInputStream(packet))
            val pts = frameIn.readLong()
            val frameFlags = frameIn.readInt()
            val size = frameIn.readInt()
            if (size !in 1..8_000_000) throw IllegalStateException("Quadro inválido: $size bytes")
            val bytes = ByteArray(size); frameIn.readFully(bytes)
            var index = codec.dequeueInputBuffer(10_000)
            while (index < 0 && running) index = codec.dequeueInputBuffer(10_000)
            if (index >= 0) {
                val buffer = codec.getInputBuffer(index) ?: throw IllegalStateException("Buffer do decoder indisponível")
                buffer.clear()
                if (size > buffer.remaining()) throw IllegalStateException("Quadro excede o buffer do decoder")
                buffer.put(bytes)
                codec.queueInputBuffer(index, 0, size, pts, 0)
            }
            var outIndex = codec.dequeueOutputBuffer(info, 10_000)
            while (outIndex >= 0) {
                codec.releaseOutputBuffer(outIndex, true)
                outIndex = codec.dequeueOutputBuffer(info, 0)
            }
        }
    }


    private fun createAndStartDecoder(format: MediaFormat, surface: Surface): MediaCodec {
        val infos = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
            .filter { !it.isEncoder && it.supportedTypes.any { type -> type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } }
            .sortedBy { info ->
                val name = info.name.lowercase()
                if (name.contains("google") || name.contains("software") || name.contains("c2.android")) 1 else 0
            }
        var lastError: Exception? = null
        for (info in infos) {
            var candidate: MediaCodec? = null
            try {
                candidate = MediaCodec.createByCodecName(info.name)
                candidate.configure(format, surface, null, 0)
                candidate.start()
                updateStatus("Decoder ativo: ${info.name}")
                return candidate
            } catch (e: Exception) {
                lastError = e
                try { candidate?.release() } catch (_: Exception) {}
            }
        }
        throw IllegalStateException("Nenhum decoder H.264 conseguiu iniciar: ${lastError?.message ?: "codec indisponível"}", lastError)
    }

    private fun readEncrypted(input: DataInputStream, key: SecretKey, prefix: ByteArray, expected: Long): ByteArray {
        val size = input.readInt()
        if (size !in 16..8_100_000) throw IllegalStateException("Pacote criptografado inválido: $size")
        val counter = input.readLong()
        if (counter != expected) throw SecurityException("Sequência criptografada inválida")
        val encrypted = ByteArray(size); input.readFully(encrypted)
        return StreamCrypto.decrypt(key, prefix, counter, encrypted)
    }

    private fun releaseDecoder() {
        try { decoder?.stop() } catch (_: Exception) {}
        try { decoder?.release() } catch (_: Exception) {}
        decoder = null
        connected = false
    }

    private fun stopReceiver() {
        running = false
        activeSurface = null
        try { discoverySocket?.close() } catch (_: Exception) {}
        try { multicastLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}; multicastLock = null
        try { client?.close() } catch (_: Exception) {}
        try { server?.close() } catch (_: Exception) {}
        releaseDecoder()
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }
    override fun onDestroy() { stopReceiver(); super.onDestroy() }
}
