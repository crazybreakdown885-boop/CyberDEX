package com.cyberdex

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface

class MainActivity : Activity() {
    private val cyan = Color.rgb(0, 207, 255)
    private fun label(text: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color); gravity = Gravity.CENTER
    }
    private fun button(text: String) = Button(this).apply {
        this.text = text; isAllCaps = false; setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(15, 38, 54))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(28, 24, 28, 24); setBackgroundColor(Color.rgb(5,5,5))
        }
        val logo = ImageView(this).apply { setImageResource(R.drawable.tux_logo); adjustViewBounds = true }
        root.addView(logo, LinearLayout.LayoutParams(150,150))
        val brand = label("cyberDEX", 34f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            text = android.text.SpannableString("cyberDEX").apply {
                setSpan(android.text.style.ForegroundColorSpan(Color.WHITE),0,5,0)
                setSpan(android.text.style.ForegroundColorSpan(cyan),5,8,0)
            }
        }
        root.addView(brand)
        root.addView(label("WIRELESS  •  USB DISPLAY", 11f, Color.GRAY))
        val spacer = View(this); root.addView(spacer, LinearLayout.LayoutParams(1,24))
        root.addView(button("Transmitir tela").apply {
            setOnClickListener {
                val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), 71)
            }
        }, LinearLayout.LayoutParams(-1,56))
        val receiver = button("Receber transmissão")
        receiver.setOnClickListener { startActivity(Intent(this, ReceiverActivity::class.java)) }
        root.addView(receiver, LinearLayout.LayoutParams(-1,56).apply { topMargin = 12 })
        root.addView(label("Android 5.0+  •  Conexão local", 12f, Color.GRAY).apply {
            setPadding(0,24,0,0)
        })
        setContentView(root)
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 71 && resultCode == RESULT_OK && data != null) {
            Toast.makeText(this, "Permissão concedida. Próxima etapa: conectar ao receptor.", Toast.LENGTH_LONG).show()
        }
    }
}
