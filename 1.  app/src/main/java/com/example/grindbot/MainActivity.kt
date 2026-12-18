package com.example.grindbot

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val info = TextView(this).apply {
            textSize = 16f
            text = "GrindBot\n\n" +
                "1. Нажми первую кнопку и включи службу GrindBot.\n" +
                "2. Если переключатель серый — нажми вторую кнопку: три точки → " +
                "«Разрешить ограниченные настройки».\n" +
                "3. Открой игру. Громкость ВВЕРХ — старт, громкость ВНИЗ — стоп."
        }

        val btnAccess = Button(this).apply {
            text = "Открыть спец. возможности"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnApp = Button(this).apply {
            text = "Настройки приложения"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        root.addView(info)
        root.addView(btnAccess)
        root.addView(btnApp)
        setContentView(root)
    }
}
