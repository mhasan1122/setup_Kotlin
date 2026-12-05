package com.example.learnkotlin

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class SetupAuthActivity : AppCompatActivity() {

    private lateinit var store: SecurityStore
    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var errorView: TextView
    private lateinit var pinPad: PinPadView
    private lateinit var patternLock: PatternLockView

    private var mode: AuthMethod = AuthMethod.PIN
    private var firstPin: String? = null
    private var firstPattern: List<Int>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeToEdgeHelper.enable(this)

        store = SecurityStore(this)
        mode = when (intent.getStringExtra(EXTRA_MODE)) {
            AuthMethod.PATTERN.name -> AuthMethod.PATTERN
            else -> AuthMethod.PIN
        }

        val bgColor = ContextCompat.getColor(this, R.color.emerald_bg)
        val primaryColor = ContextCompat.getColor(this, R.color.emerald_primary)
        val textPrimary = ContextCompat.getColor(this, R.color.emerald_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.emerald_text_secondary)
        val errorColor = ContextCompat.getColor(this, R.color.emerald_error)
        val surfaceColor = ContextCompat.getColor(this, R.color.emerald_surface)
        val borderColor = ContextCompat.getColor(this, R.color.emerald_border)

        val root = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bgColor)
        }
        EdgeToEdgeHelper.applySystemBarInsets(root)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val badge = TextView(this).apply {
            text = "EMERALD SECURE"
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.14f
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), borderColor)
            }
        }

        titleView = TextView(this).apply {
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(8))
        }

        subtitleView = TextView(this).apply {
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }

        errorView = TextView(this).apply {
            setTextColor(errorColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            setPadding(0, 0, 0, dp(12))
        }

        pinPad = PinPadView(this).apply {
            setBiometricVisible(false)
            onPinComplete = { pin -> handlePinEntered(pin) }
        }

        patternLock = PatternLockView(this).apply {
            onPatternStart = { errorView.visibility = View.INVISIBLE }
            onPatternComplete = { pattern -> handlePatternEntered(pattern) }
        }

        val cancelBtn = TextView(this).apply {
            text = "Cancel"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            setOnClickListener {
                setResult(RESULT_CANCELED)
                finish()
            }
        }

        content.addView(badge)
        content.addView(titleView)
        content.addView(subtitleView)
        content.addView(errorView)

        if (mode == AuthMethod.PIN) {
            content.addView(pinPad)
        } else {
            content.addView(patternLock)
        }
        content.addView(cancelBtn)

        root.addView(content)
        setContentView(root)
        updatePromptText()
    }

    private fun updatePromptText() {
        if (mode == AuthMethod.PIN) {
            if (firstPin == null) {
                titleView.text = "Set 4-Digit PIN"
                subtitleView.text = "Choose a secure numeric PIN"
            } else {
                titleView.text = "Confirm Your PIN"
                subtitleView.text = "Re-enter the same 4-digit PIN"
            }
        } else {
            if (firstPattern == null) {
                titleView.text = "Draw Unlock Pattern"
                subtitleView.text = "Connect at least 4 dots"
            } else {
                titleView.text = "Confirm Pattern"
                subtitleView.text = "Draw the same pattern again"
            }
        }
    }

    private fun handlePinEntered(pin: String) {
        errorView.visibility = View.INVISIBLE
        if (firstPin == null) {
            firstPin = pin
            pinPad.clearPin()
            updatePromptText()
        } else if (firstPin == pin) {
            store.savePin(pin)
            if (!store.hasPattern()) {
                store.preferredAuthMethod = AuthMethod.PIN
            }
            setResult(RESULT_OK)
            finish()
        } else {
            firstPin = null
            errorView.text = "PINs did not match. Try again."
            errorView.visibility = View.VISIBLE
            pinPad.showError()
            updatePromptText()
        }
    }

    private fun handlePatternEntered(pattern: List<Int>) {
        errorView.visibility = View.INVISIBLE
        if (pattern.size < 4) {
            errorView.text = "Connect at least 4 dots."
            errorView.visibility = View.VISIBLE
            patternLock.showError()
            return
        }

        if (firstPattern == null) {
            firstPattern = pattern
            patternLock.clearPattern()
            updatePromptText()
        } else if (firstPattern == pattern) {
            store.savePattern(pattern)
            store.preferredAuthMethod = AuthMethod.PATTERN
            setResult(RESULT_OK)
            finish()
        } else {
            firstPattern = null
            errorView.text = "Patterns did not match. Draw again."
            errorView.visibility = View.VISIBLE
            patternLock.showError()
            updatePromptText()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_MODE = "extra_mode"

        fun createIntent(context: Context, mode: AuthMethod): Intent =
            Intent(context, SetupAuthActivity::class.java).apply {
                putExtra(EXTRA_MODE, mode.name)
            }
    }
}
