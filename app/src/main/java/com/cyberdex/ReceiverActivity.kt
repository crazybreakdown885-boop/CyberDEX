package com.cyberdex

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface

class ReceiverActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(24,24,24,24); setBackgroundColor(Color.BLACK)
        }
        val logo = ImageView(this).apply { setImageResource(R.drawable.tux_logo) }
        root.addView(logo, LinearLayout.LayoutParams(120,120))
        root.addView(TextView(this).apply {
            text = "cyberDEX"; textSize = 30f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "RECEPTOR"; textSize = 11f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(0,207,255))
        })
        val ip = EditText(this).apply {
            hint = "IP do dispositivo transmissor"; setSingleLine(true)
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        }
        root.addView(ip, LinearLayout.LayoutParams(-1,54))
        val pin = EditText(this).apply {
            hint = "Código de pareamento"; inputType = 2; setSingleLine(true)
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        }
        root.addView(pin, LinearLayout.LayoutParams(-1,54))
        root.addView(Button(this).apply {
            text = "Aguardar transmissão"; isAllCaps = false
            setOnClickListener {
                Toast.makeText(this@ReceiverActivity, "Receptor visual pronto; transporte de vídeo será ativado na próxima etapa.", Toast.LENGTH_LONG).show()
            }
        }, LinearLayout.LayoutParams(-1,54))
        setContentView(root)
    }
}
