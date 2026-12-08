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
import android.view.View
import android.widget.*
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val cyan = Color.rgb(0, 210, 255)
    private val bg = Color.rgb(5, 9, 15)
    private val panel = Color.rgb(15, 24, 34)
    private var selectedBitrate = 1_000_000
    private var selectedWidth = 854
    private var selectedFps = 24
    private var connectionMode = "Automático"
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(t: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
    }
    private fun styledButton(t: String, primary: Boolean = false) = Button(this).apply {
        text = t; isAllCaps = false; textSize = 15f; setTextColor(if (primary) Color.BLACK else Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(if (primary) cyan else Color.rgb(28, 42, 55))
        minHeight = dp(52)
    }
    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(17), dp(17), dp(17))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(panel); cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.rgb(28, 68, 86))
        }
    }
    private fun section(t: String) = text(t, 11f, cyan).apply {
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = .12f
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg; window.navigationBarColor = bg
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(3, 7, 12), Color.rgb(5, 18, 29), Color.rgb(3, 7, 12)))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.tux_logo); adjustViewBounds = true; contentDescription = "Mascote cyberDEX"
        }, LinearLayout.LayoutParams(dp(94), dp(94)))
        header.addView(text("cyberDEX", 32f).apply {
            typeface = Typeface.DEFAULT_BOLD
            this.text = android.text.SpannableString("cyberDEX").apply {
                setSpan(android.text.style.ForegroundColorSpan(Color.WHITE), 0, 5, 0)
                setSpan(android.text.style.ForegroundColorSpan(cyan), 5, 8, 0)
            }
        })
        header.addView(text("LOCAL DISPLAY LINK  /  WI-FI + USB", 10f, Color.rgb(0, 210, 255)).apply { letterSpacing = .16f; setPadding(0, dp(4), 0, dp(2)) })
        header.addView(text("TRANSMISSÃO DIRETA • CRIPTOGRAFIA AES-GCM", 9f, Color.GRAY).apply { letterSpacing = .08f })
        root.addView(header)

        val transportCard = card()
        transportCard.addView(section("01  /  TRANSPORTE"))
        transportCard.addView(text("Como os aparelhos vão se conectar?", 13f, Color.LTGRAY).apply { setPadding(0, dp(8), 0, dp(5)) })
        val transport = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("AUTOMÁTICO • Wi-Fi ou USB", "WI-FI • rede local", "USB • RNDIS"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    connectionMode = when(position) { 1 -> "Wi-Fi"; 2 -> "USB/RNDIS"; else -> "Automático" }
                }
            }
        }
        transportCard.addView(transport, LinearLayout.LayoutParams(-1, dp(48)))
        transportCard.addView(text("USB usa rede RNDIS do Android, com blocos de vídeo criptografados enviados em tempo real. Se não aparecer IP USB, confira cabo, tethering e suporte da ROM. Para reduzir interferência no Wi-Fi, prefira 5 GHz; o canal é controlado pelo roteador, não pelo app.", 11f, Color.GRAY).apply {
            setPadding(0, dp(5), 0, 0)
        })
        root.addView(transportCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })

        val qualityCard = card()
        qualityCard.addView(section("02  /  QUALIDADE"))
        qualityCard.addView(text("Escolha o equilíbrio entre nitidez e fluidez.", 13f, Color.LTGRAY).apply { setPadding(0, dp(8), 0, dp(5)) })
        val quality = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("ECONÔMICA • 640 px / 20 FPS", "EQUILIBRADA • 854 px / 24 FPS", "ALTA • até 1280 px / 30 FPS"))
            setSelection(1)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    when(position) {
                        0 -> { selectedBitrate = 500_000; selectedWidth = 640; selectedFps = 20 }
                        1 -> { selectedBitrate = 1_000_000; selectedWidth = 854; selectedFps = 24 }
                        else -> { selectedBitrate = 1_800_000; selectedWidth = 1280; selectedFps = 30 }
                    }
                }
            }
        }
        qualityCard.addView(quality, LinearLayout.LayoutParams(-1, dp(48)))
        qualityCard.addView(text("Ajuste adaptativo de bitrate ativo durante a transmissão.", 11f, Color.GRAY).apply { setPadding(0, dp(5), 0, 0) })
        root.addView(qualityCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val actionCard = card()
        actionCard.addView(section("03  /  INICIAR"))
        actionCard.addView(styledButton("Transmitir esta tela", true).apply {
            setOnClickListener {
                try {
                    val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    startActivityForResult(manager.createScreenCaptureIntent(), 71)
                } catch (e: Exception) { toast("Não foi possível abrir a captura: ${e.message}") }
            }
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(12) })
        actionCard.addView(styledButton("Receber transmissão").apply {
            setOnClickListener { startActivity(Intent(this@MainActivity, ReceiverActivity::class.java)) }
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8) })
        root.addView(actionCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        root.addView(text("H.264  •  AES-GCM  •  REDE LOCAL", 10f, Color.GRAY).apply {
            gravity = Gravity.CENTER; letterSpacing = .12f; setPadding(0, dp(18), 0, 0)
        })
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 71) return
        if (resultCode != RESULT_OK || data == null) { toast("Permissão de captura não concedida."); return }
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val ip = EditText(this).apply {
            hint = "IP do receptor (Wi-Fi ou USB)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY)
        }
        val pin = EditText(this).apply {
            hint = "PIN de 6 dígitos"; inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY)
        }
        fields.addView(ip); fields.addView(pin)
        val dialog = AlertDialog.Builder(this).setTitle("Conectar • $connectionMode")
            .setMessage("Abra o receptor no outro aparelho. Para USB, selecione USB/RNDIS nos dois e use o IP USB exibido no receptor.")
            .setView(fields).setNegativeButton("Cancelar", null)
            .setNeutralButton("Buscar na rede", null).setPositiveButton("Conectar", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if (connectionMode == "USB/RNDIS") {
                    toast("Busca automática por broadcast é voltada ao Wi-Fi. Use o IP USB mostrado no receptor.")
                    return@setOnClickListener
                }
                val b = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                b.isEnabled = false; b.text = "Procurando…"
                thread {
                    val found = discoverReceiver()
                    runOnUiThread {
                        b.isEnabled = true; b.text = "Buscar na rede"
                        if (found != null) { ip.setText(found.first); pin.setText(found.second); toast("Receptor encontrado!") }
                        else toast("Não encontrado. Confira a rede ou informe o IP manualmente.")
                    }
                }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val host = ip.text.toString().trim()
                val code = pin.text.toString().trim()
                if (host.isBlank() || code.length != 6 || code.any { !it.isDigit() }) {
                    toast("Confira o IP e o PIN de 6 dígitos."); return@setOnClickListener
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
                    toast("Conectando por $connectionMode…"); dialog.dismiss()
                } catch (e: Exception) { toast("Não foi possível iniciar: ${e.message}") }
            }
        }
        dialog.show()
    }

    private fun discoverReceiver(): Pair<String, String>? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket(); socket.broadcast = true; socket.soTimeout = 650
            val query = "CYBERDEX_DISCOVER_V1".toByteArray(Charsets.UTF_8)
            val broadcast = DatagramPacket(query, query.size, InetAddress.getByName("255.255.255.255"), 5001)
            val end = System.currentTimeMillis() + 4500
            while (System.currentTimeMillis() < end) {
                socket.send(broadcast)
                val data = ByteArray(256); val response = DatagramPacket(data, data.size)
                try {
                    socket.receive(response)
                    val parts = String(response.data, 0, response.length, Charsets.UTF_8).split("|")
                    if (parts.size == 3 && parts[0] == "CYBERDEX_HERE_V1") return response.address.hostAddress to parts[1]
                } catch (_: java.net.SocketTimeoutException) {}
            }
            null
        } catch (_: Exception) { null } finally { socket?.close() }
    }
}
