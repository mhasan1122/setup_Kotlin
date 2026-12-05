package com.example.learnkotlin

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class OverlayLockManager(
    private val context: Context,
    private val store: SecurityStore
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null
    private var lockedPackage: String? = null

    val isShowing: Boolean
        get() = overlayView != null

    fun show(packageName: String) {
        if (!Settings.canDrawOverlays(context)) return
        if (overlayView != null && lockedPackage == packageName) return
        dismiss()

        lockedPackage = packageName
        val themedContext = ContextThemeWrapper(context, R.style.Theme_EmeraldSecure)

        val bgColor = ContextCompat.getColor(themedContext, R.color.emerald_bg)
        val primaryColor = ContextCompat.getColor(themedContext, R.color.emerald_primary)
        val surfaceColor = ContextCompat.getColor(themedContext, R.color.emerald_surface)
        val borderColor = ContextCompat.getColor(themedContext, R.color.emerald_border)
        val textPrimary = ContextCompat.getColor(themedContext, R.color.emerald_text_primary)
        val textSecondary = ContextCompat.getColor(themedContext, R.color.emerald_text_secondary)
        val errorColor = ContextCompat.getColor(themedContext, R.color.emerald_error)

        val density = themedContext.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val root = object : FrameLayout(themedContext) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    val home = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(home)
                    dismiss()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(bgColor)
            isFocusableInTouchMode = true
            requestFocus()
        }

        val container = LinearLayout(themedContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(48), dp(24), dp(48))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val iconView = ImageView(themedContext).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            try {
                setImageDrawable(context.packageManager.getApplicationIcon(packageName))
            } catch (_: Exception) {
                setImageResource(android.R.drawable.ic_lock_lock)
                setColorFilter(primaryColor)
            }
        }

        val appLabel = try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            "Locked App"
        }

        val titleView = TextView(themedContext).apply {
            text = appLabel
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }

        val subtitleView = TextView(themedContext).apply {
            text = "Protected by Emerald Secure"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(14))
        }

        val errorView = TextView(themedContext).apply {
            setTextColor(errorColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            setPadding(0, 0, 0, dp(8))
        }

        val pinPad = PinPadView(themedContext).apply {
            setBiometricVisible(false)
            onPinComplete = { entered ->
                if (store.verifyPin(entered)) {
                    store.markAppUnlocked(packageName)
                    dismiss()
                } else {
                    errorView.text = "Incorrect PIN"
                    errorView.visibility = View.VISIBLE
                    showError()
                }
            }
        }

        val patternLock = PatternLockView(themedContext).apply {
            onPatternStart = { errorView.visibility = View.INVISIBLE }
            onPatternComplete = { pattern ->
                if (store.verifyPattern(pattern)) {
                    store.markAppUnlocked(packageName)
                    dismiss()
                } else {
                    errorView.text = "Incorrect Pattern"
                    errorView.visibility = View.VISIBLE
                    showError()
                }
            }
        }

        var currentMethod = when {
            store.preferredAuthMethod == AuthMethod.PATTERN && store.hasPattern() -> AuthMethod.PATTERN
            store.hasPin() -> AuthMethod.PIN
            else -> AuthMethod.PATTERN
        }

        val switchBtn = TextView(themedContext).apply {
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), borderColor)
            }
            visibility = if (store.hasPin() && store.hasPattern()) View.VISIBLE else View.GONE
        }

        fun applyMethod() {
            if (currentMethod == AuthMethod.PIN) {
                pinPad.visibility = View.VISIBLE
                patternLock.visibility = View.GONE
                switchBtn.text = "Use Pattern"
            } else {
                pinPad.visibility = View.GONE
                patternLock.visibility = View.VISIBLE
                switchBtn.text = "Use PIN"
            }
        }

        switchBtn.setOnClickListener {
            currentMethod = if (currentMethod == AuthMethod.PIN) AuthMethod.PATTERN else AuthMethod.PIN
            errorView.visibility = View.INVISIBLE
            applyMethod()
        }
        applyMethod()

        container.addView(iconView)
        container.addView(titleView)
        container.addView(subtitleView)
        container.addView(errorView)
        container.addView(pinPad)
        container.addView(patternLock)
        container.addView(switchBtn)
        root.addView(container)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )

        try {
            windowManager.addView(root, params)
            overlayView = root
        } catch (_: Exception) {
            overlayView = null
        }
    }

    fun dismiss() {
        val view = overlayView ?: return
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
        overlayView = null
        lockedPackage = null
    }
}
