package com.example.learnkotlin

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.TranslateAnimation
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class PinPadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    var onPinComplete: ((String) -> Unit)? = null
    var onBiometricClick: (() -> Unit)? = null

    private val pinBuilder = StringBuilder()
    private val dotViews = mutableListOf<View>()
    private lateinit var dotsContainer: LinearLayout
    private lateinit var bioButton: TextView

    private val primaryColor = ContextCompat.getColor(context, R.color.emerald_primary)
    private val surfaceColor = ContextCompat.getColor(context, R.color.emerald_surface)
    private val borderColor = ContextCompat.getColor(context, R.color.emerald_border)
    private val textColor = ContextCompat.getColor(context, R.color.emerald_text_primary)
    private val errorColor = ContextCompat.getColor(context, R.color.emerald_error)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        buildDots()
        buildKeypad()
    }

    fun setBiometricVisible(visible: Boolean) {
        bioButton.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        bioButton.isEnabled = visible
    }

    fun clearPin() {
        pinBuilder.clear()
        updateDots(isError = false)
    }

    fun showError() {
        updateDots(isError = true)
        val shake = TranslateAnimation(-16f, 16f, 0f, 0f).apply {
            duration = 55
            repeatCount = 4
            repeatMode = TranslateAnimation.REVERSE
        }
        dotsContainer.startAnimation(shake)
        postDelayed({
            clearPin()
        }, 450)
    }

    private fun buildDots() {
        dotsContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(24))
        }
        val dotSize = dp(14)
        val dotMargin = dp(10)
        repeat(PIN_LENGTH) {
            val dot = View(context).apply {
                layoutParams = LayoutParams(dotSize, dotSize).apply {
                    setMargins(dotMargin, 0, dotMargin, 0)
                }
            }
            dotViews.add(dot)
            dotsContainer.addView(dot)
        }
        addView(dotsContainer)
        updateDots(isError = false)
    }

    private fun buildKeypad() {
        val grid = GridLayout(context).apply {
            columnCount = 3
            rowCount = 4
        }

        val labels = listOf(
            "1", "2", "3",
            "4", "5", "6",
            "7", "8", "9",
            "BIO", "0", "⌫"
        )

        val btnSize = dp(68)
        val btnMargin = dp(8)

        labels.forEachIndexed { index, label ->
            val cell = FrameLayout(context).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = btnSize
                    height = btnSize
                    setMargins(btnMargin, btnMargin, btnMargin, btnMargin)
                    rowSpec = GridLayout.spec(index / 3)
                    columnSpec = GridLayout.spec(index % 3)
                }
            }

            val button = TextView(context).apply {
                text = if (label == "BIO") "FP" else label
                setTextColor(if (label == "BIO") primaryColor else textColor)
                setTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    if (label == "BIO") 14f else 22f
                )
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (label == "BIO" || label == "⌫") surfaceColor else surfaceColor)
                    setStroke(dp(1), borderColor)
                }
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )

                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    when (label) {
                        "BIO" -> onBiometricClick?.invoke()
                        "⌫" -> {
                            if (pinBuilder.isNotEmpty()) {
                                pinBuilder.deleteCharAt(pinBuilder.length - 1)
                                updateDots(isError = false)
                            }
                        }
                        else -> appendDigit(label)
                    }
                }
            }

            if (label == "BIO") {
                bioButton = button
                button.visibility = View.INVISIBLE
                button.isEnabled = false
            }

            cell.addView(button)
            grid.addView(cell)
        }

        addView(grid)
    }

    private fun appendDigit(digit: String) {
        if (pinBuilder.length >= PIN_LENGTH) return
        pinBuilder.append(digit)
        updateDots(isError = false)
        if (pinBuilder.length == PIN_LENGTH) {
            val entered = pinBuilder.toString()
            postDelayed({
                onPinComplete?.invoke(entered)
            }, 90)
        }
    }

    private fun updateDots(isError: Boolean) {
        dotViews.forEachIndexed { index, view ->
            val filled = index < pinBuilder.length
            view.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                when {
                    isError -> {
                        setColor(errorColor)
                    }
                    filled -> {
                        setColor(primaryColor)
                    }
                    else -> {
                        setColor(0x00000000)
                        setStroke(dp(2), borderColor)
                    }
                }
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val PIN_LENGTH = 4
    }
}
