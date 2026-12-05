package com.example.learnkotlin

import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var clickCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val titleText = TextView(this).apply {
            text = "Hello Kotlin on Android!"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        val countText = TextView(this).apply {
            text = "Clicks: $clickCount"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        val button = Button(this).apply {
            text = "Tap Me"
            setOnClickListener {
                clickCount++
                countText.text = "Clicks: $clickCount"
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(titleText)
            addView(countText)
            addView(button)
        }

        setContentView(layout)
    }
}
