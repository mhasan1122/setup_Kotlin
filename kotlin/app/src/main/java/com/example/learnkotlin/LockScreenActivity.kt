package com.example.learnkotlin

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class LockScreenActivity : AppCompatActivity() {

    private lateinit var store: SecurityStore
    private lateinit var pinPad: PinPadView
    private lateinit var patternLock: PatternLockView
    private lateinit var errorView: TextView
    private lateinit var switchMethodBtn: TextView
    private lateinit var bioPromptBtn: TextView

    private var targetPackage: String? = null
    private var isSelfGate: Boolean = false
    private var currentMethod: AuthMethod = AuthMethod.PIN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeToEdgeHelper.enable(this)

        store = SecurityStore(this)
        targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE)
        isSelfGate = intent.getBooleanExtra(EXTRA_SELF_GATE, false)

        if (!store.hasAnyCredential()) {
            setResult(RESULT_OK)
            finish()
            return
        }

        currentMethod = resolveInitialMethod()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isSelfGate) {
                    setResult(RESULT_CANCELED)
                    finish()
                } else {
                    val home = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(home)
                    finish()
                }
            }
        })

        buildUi()
        applyAuthMethod()

        if (store.isBiometricEnabled && BiometricHelper.isAvailable(this)) {
            window.decorView.post { triggerBiometric() }
        }
    }

    private fun resolveInitialMethod(): AuthMethod {
        val preferred = store.preferredAuthMethod
        return when {
            preferred == AuthMethod.PATTERN && store.hasPattern() -> AuthMethod.PATTERN
            preferred == AuthMethod.PIN && store.hasPin() -> AuthMethod.PIN
            store.hasPin() -> AuthMethod.PIN
            else -> AuthMethod.PATTERN
        }
    }

    private fun buildUi() {
        val bgColor = ContextCompat.getColor(this, R.color.emerald_bg)
        val primaryColor = ContextCompat.getColor(this, R.color.emerald_primary)
        val surfaceColor = ContextCompat.getColor(this, R.color.emerald_surface)
        val borderColor = ContextCompat.getColor(this, R.color.emerald_border)
        val textPrimary = ContextCompat.getColor(this, R.color.emerald_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.emerald_text_secondary)
        val errorColor = ContextCompat.getColor(this, R.color.emerald_error)

        val root = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bgColor)
        }
        EdgeToEdgeHelper.applySystemBarInsets(root)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
        }

        val appIconView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            val pkg = targetPackage
            if (!pkg.isNullOrEmpty()) {
                try {
                    setImageDrawable(packageManager.getApplicationIcon(pkg))
                } catch (_: Exception) {
                    setImageResource(android.R.drawable.ic_lock_lock)
                    setColorFilter(primaryColor)
                }
            } else {
                setImageResource(android.R.drawable.ic_lock_lock)
                setColorFilter(primaryColor)
            }
        }

        val appLabel = resolveTargetLabel()
        val titleView = TextView(this).apply {
            text = appLabel
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }

        val subtitleView = TextView(this).apply {
            text = "Protected by Emerald Secure"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(14))
        }

        errorView = TextView(this).apply {
            setTextColor(errorColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            setPadding(0, 0, 0, dp(8))
        }

        val bioAvailable = store.isBiometricEnabled && BiometricHelper.isAvailable(this)

        pinPad = PinPadView(this).apply {
            setBiometricVisible(bioAvailable)
            onBiometricClick = { triggerBiometric() }
            onPinComplete = { entered ->
                if (store.verifyPin(entered)) {
                    onUnlocked()
                } else {
                    errorView.text = "Incorrect PIN"
                    errorView.visibility = View.VISIBLE
                    showError()
                }
            }
        }

        patternLock = PatternLockView(this).apply {
            onPatternStart = { errorView.visibility = View.INVISIBLE }
            onPatternComplete = { pattern ->
                if (store.verifyPattern(pattern)) {
                    onUnlocked()
                } else {
                    errorView.text = "Incorrect Pattern"
                    errorView.visibility = View.VISIBLE
                    showError()
                }
            }
        }

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        }

        switchMethodBtn = TextView(this).apply {
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), borderColor)
            }
            setOnClickListener {
                currentMethod = if (currentMethod == AuthMethod.PIN) {
                    AuthMethod.PATTERN
                } else {
                    AuthMethod.PIN
                }
                errorView.visibility = View.INVISIBLE
                applyAuthMethod()
            }
        }

        bioPromptBtn = TextView(this).apply {
            text = "Biometrics"
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), borderColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(12)
            }
            visibility = if (bioAvailable) View.VISIBLE else View.GONE
            setOnClickListener { triggerBiometric() }
        }

        actionsRow.addView(switchMethodBtn)
        actionsRow.addView(bioPromptBtn)

        container.addView(appIconView)
        container.addView(titleView)
        container.addView(subtitleView)
        container.addView(errorView)
        container.addView(pinPad)
        container.addView(patternLock)
        container.addView(actionsRow)

        root.addView(container)
        setContentView(root)
    }

    private fun applyAuthMethod() {
        val canSwitch = store.hasPin() && store.hasPattern()
        switchMethodBtn.visibility = if (canSwitch) View.VISIBLE else View.GONE

        if (currentMethod == AuthMethod.PIN) {
            pinPad.visibility = View.VISIBLE
            patternLock.visibility = View.GONE
            switchMethodBtn.text = "Use Pattern"
        } else {
            pinPad.visibility = View.GONE
            patternLock.visibility = View.VISIBLE
            switchMethodBtn.text = "Use PIN"
        }
    }

    private fun triggerBiometric() {
        BiometricHelper.authenticate(
            activity = this,
            title = "Emerald Secure",
            subtitle = "Unlock ${resolveTargetLabel()}",
            onSuccess = { onUnlocked() },
            onError = { msg ->
                errorView.text = msg
                errorView.visibility = View.VISIBLE
            }
        )
    }

    private fun onUnlocked() {
        targetPackage?.let { store.markAppUnlocked(it) }
        setResult(RESULT_OK)
        finish()
    }

    private fun resolveTargetLabel(): String {
        val pkg = targetPackage ?: return "Emerald Secure"
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            "Locked App"
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        private const val EXTRA_SELF_GATE = "extra_self_gate"

        fun createAppLockIntent(context: Context, packageName: String): Intent =
            Intent(context, LockScreenActivity::class.java).apply {
                putExtra(EXTRA_TARGET_PACKAGE, packageName)
                putExtra(EXTRA_SELF_GATE, false)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

        fun createSelfGateIntent(context: Context): Intent =
            Intent(context, LockScreenActivity::class.java).apply {
                putExtra(EXTRA_SELF_GATE, true)
            }
    }
}
