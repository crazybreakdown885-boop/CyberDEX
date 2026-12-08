package com.cyberdex

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val cyan = Color.rgb(0, 207, 255)
    private val panel = Color.rgb(15, 23, 32)
    private var selectedBitrate = 1_200_000
    private var selectedWidth = 960
    private var selectedFps = 24
    private var connectionMode = "Wi-Fi"
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun label(t: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER
    }
    private fun button(t: String) = Button(this).apply {
        text = t; isAllCaps = false; textSize = 15f; setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(panel); minHeight = dp(54)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 8, 12)
        window.navigationBarColor = Color.rgb(5, 8, 12)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(24)); setBackgroundColor(Color.rgb(5, 8, 12))
        }
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.tux_logo); adjustViewBounds = true; contentDescription = "cyberDEX"
        }, LinearLayout.LayoutParams(dp(112), dp(112)))
        root.addView(label("cyberDEX", 31f).apply {
            typeface = Typeface.DEFAULT_BOLD
            text = android.text.SpannableString("cyberDEX").apply {
                setSpan(android.text.style.ForegroundColorSpan(Color.WHITE), 0, 5, 0)
                setSpan(android.text.style.ForegroundColorSpan(cyan), 5, 8, 0)
            }
        })
        root.addView(label("ANDROID SCREEN LINK  •  LOCAL", 10f, Color.GRAY))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(16), dp(15), dp(16))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(panel); cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.rgb(28, 58, 73))
            }
        }
        card.addView(label("TRANSMISSÃO", 11f, cyan))
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Wi-Fi local", "USB direto • RNDIS"))
            setSelection(0)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    connectionMode = if (position == 1) "USB/RNDIS" else "Wi-Fi"
                }
            }
        }
        card.addView(mode, LinearLayout.LayoutParams(-1, dp(48)))
        card.addView(label("Qualidade", 12f, Color.LTGRAY).apply { gravity = Gravity.START; setPadding(0, dp(8), 0, 0) })
        val quality = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Econômica • 480p / 20 FPS", "Equilibrada • 960p / 24 FPS", "Alta • 1280p / 30 FPS"))
            setSelection(1)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    when(position) {
                        0 -> { selectedBitrate = 550_000; selectedWidth = 640; selectedFps = 20 }
                        1 -> { selectedBitrate = 1_200_000; selectedWidth = 960; selectedFps = 24 }
                        else -> { selectedBitrate = 2_000_000; selectedWidth = 1280; selectedFps = 30 }
                    }
                }
            }
        }
        card.addView(quality, LinearLayout.LayoutParams(-1, dp(48)))
        card.addView(label("Taxa de bits adaptativa ativada: reduz ou aumenta a qualidade conforme a rede.", 11f, Color.LTGRAY).apply {
            gravity = Gravity.START; setPadding(0, dp(6), 0, dp(8))
        })
        card.addView(button("Transmitir tela").apply {
            setOnClickListener {
                try {
                    val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    startActivityForResult(manager.createScreenCaptureIntent(), 71)
                } catch (e: Exception) { showError("Não foi possível abrir a captura: ${e.message}") }
            }
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8) })
        card.addView(button("Receber transmissão").apply {
            setOnClickListener { startActivity(Intent(this@MainActivity, ReceiverActivity::class.java)) }
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8) })
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
        root.addView(label("SEM NUVEM  •  PIN CRIPTOGRAFADO  •  H.264", 10f, Color.GRAY).apply { setPadding(0, dp(18), 0, 0) })
        root.addView(label("USB requer suporte a rede USB/RNDIS no Android e no cabo/adaptador.", 10f, Color.GRAY).apply {
            setPadding(0, dp(8), 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun showError(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 71) return
        if (resultCode != RESULT_OK || data == null) { showError("Permissão de captura não concedida."); return }
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val ip = EditText(this).apply {
            hint = "IP do receptor (Wi-Fi ou USB/RNDIS)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY)
        }
        val pin = EditText(this).apply {
            hint = "Código de 6 dígitos"; inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY)
        }
        fields.addView(ip); fields.addView(pin)
        val dialog = AlertDialog.Builder(this).setTitle("Conectar • $connectionMode")
            .setMessage("No receptor, deixe a tela Receber transmissão aberta. Use a busca automática ou informe o IP e o PIN exibidos.")
            .setView(fields).setNegativeButton("Cancelar", null)
            .setNeutralButton("Buscar automaticamente", null)
            .setPositiveButton("Transmitir", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = false
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text = "Procurando…"
                thread {
                    val found = discoverReceiver()
                    runOnUiThread {
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = true
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text = "Buscar automaticamente"
                        if (found != null) { ip.setText(found.first); pin.setText(found.second); Toast.makeText(this, "Receptor encontrado!", Toast.LENGTH_SHORT).show() }
                        else Toast.makeText(this, "Nenhum receptor encontrado. Confira a mesma rede ou informe o IP manualmente.", Toast.LENGTH_LONG).show()
                    }
                }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val host = ip.text.toString().trim()
                val code = pin.text.toString().trim()
                if (host.isBlank() || code.length != 6 || code.any { !it.isDigit() }) {
                    showError("Confira o IP e o código de 6 dígitos."); return@setOnClickListener
                }
                val service = Intent(this, SenderService::class.java).apply {
                    putExtra(SenderService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(SenderService.EXTRA_DATA, data)
                    putExtra(SenderService.EXTRA_HOST, host)
                    putExtra(SenderService.EXTRA_PIN, code)
                    putExtra(SenderService.EXTRA_BITRATE, selectedBitrate)
                    putExtra(SenderService.EXTRA_MAX_WIDTH, selectedWidth)
                    putExtra(SenderService.EXTRA_FPS, selectedFps)
                }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    Toast.makeText(this, "Conectando por $connectionMode…", Toast.LENGTH_LONG).show()
                    dialog.dismiss()
                } catch (e: Exception) { showError("Não foi possível iniciar: ${e.message}") }
            }
        }
        dialog.show()
    }

    private fun discoverReceiver(): Pair<String, String>? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            socket.broadcast = true
            socket.soTimeout = 650
            val query = "CYBERDEX_DISCOVER_V1".toByteArray(Charsets.UTF_8)
            val broadcast = DatagramPacket(query, query.size, InetAddress.getByName("255.255.255.255"), 5001)
            val end = System.currentTimeMillis() + 4500
            while (System.currentTimeMillis() < end) {
                socket.send(broadcast)
                val data = ByteArray(256)
                val response = DatagramPacket(data, data.size)
                try {
                    socket.receive(response)
                    val parts = String(response.data, 0, response.length, Charsets.UTF_8).split("|")
                    if (parts.size == 3 && parts[0] == "CYBERDEX_HERE_V1")
                        return response.address.hostAddress to parts[1]
                } catch (_: java.net.SocketTimeoutException) {}
            }
            null
        } catch (_: Exception) { null } finally { socket?.close() }
    }
}
