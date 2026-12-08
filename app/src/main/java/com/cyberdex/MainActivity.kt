package com.cyberdex

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val cyan = Color.rgb(0, 207, 255)
    private val panel = Color.rgb(15, 23, 32)
    private fun label(text: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
    }
    private fun button(text: String) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 16f
        setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(panel)
        minHeight = dp(58)
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 8, 12)
        window.navigationBarColor = Color.rgb(5, 8, 12)
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(5, 8, 12)) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(28), dp(24), dp(28))
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.tux_logo)
            adjustViewBounds = true
            contentDescription = "Mascote cyberDEX"
        }
        root.addView(logo, LinearLayout.LayoutParams(dp(132), dp(132)))
        val brand = label("cyberDEX", 32f).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            text = android.text.SpannableString("cyberDEX").apply {
                setSpan(android.text.style.ForegroundColorSpan(Color.WHITE), 0, 5, 0)
                setSpan(android.text.style.ForegroundColorSpan(cyan), 5, 8, 0)
            }
        }
        root.addView(brand)
        root.addView(label("ANDROID SCREEN LINK", 11f, Color.GRAY))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(panel); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(28, 58, 73))
            }
        }
        val status = label("Conecte os dois aparelhos à mesma rede Wi-Fi.", 14f, Color.LTGRAY)
        card.addView(status)
        val send = button("Transmitir tela").apply {
            setOnClickListener {
                try {
                    val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    startActivityForResult(manager.createScreenCaptureIntent(), 71)
                } catch (e: Exception) {
                    status.text = "Não foi possível abrir a permissão de captura: ${e.message}"
                }
            }
        }
        card.addView(send, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(18) })
        val receive = button("Receber transmissão").apply {
            setOnClickListener { startActivity(Intent(this@MainActivity, ReceiverActivity::class.java)) }
        }
        card.addView(receive, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(10) })
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(28) })
        root.addView(label("SEM NUVEM  •  PAREAMENTO LOCAL  •  H.264", 10f, Color.GRAY).apply {
            setPadding(0, dp(20), 0, 0)
        })
        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 71) return
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "Permissão de captura não concedida.", Toast.LENGTH_LONG).show()
            return
        }
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
        }
        val ip = EditText(this).apply {
            hint = "IP do aparelho receptor (ex.: 192.168.1.20)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setTextColor(Color.BLACK)
            setHintTextColor(Color.DKGRAY)
        }
        val pin = EditText(this).apply {
            hint = "Código de 6 dígitos"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine(true)
            setTextColor(Color.BLACK)
            setHintTextColor(Color.DKGRAY)
        }
        fields.addView(ip)
        fields.addView(pin)
        android.app.AlertDialog.Builder(this)
            .setTitle("Conectar ao receptor")
            .setMessage("No outro aparelho, abra Receber transmissão e copie o IP e o código.")
            .setView(fields)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Transmitir") { _, _ ->
                val host = ip.text.toString().trim()
                val code = pin.text.toString().trim()
                if (host.isBlank() || code.length != 6 || code.any { !it.isDigit() }) {
                    Toast.makeText(this, "Confira o IP e o código de 6 dígitos.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val service = Intent(this, SenderService::class.java).apply {
                    putExtra(SenderService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(SenderService.EXTRA_DATA, data)
                    putExtra(SenderService.EXTRA_HOST, host)
                    putExtra(SenderService.EXTRA_PIN, code)
                }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    Toast.makeText(this, "Conectando… confira a notificação do cyberDEX.", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Não foi possível iniciar: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            .show()
    }
}