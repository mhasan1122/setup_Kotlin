package com.example.learnkotlin

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.concurrent.Executors

data class AppEntry(
    val packageName: String,
    val label: String,
    var isLocked: Boolean
)

class AppListAdapter(
    private val packageManager: PackageManager,
    private val onToggle: (AppEntry, Boolean) -> Unit
) : RecyclerView.Adapter<AppListAdapter.AppViewHolder>() {

    private val items = mutableListOf<AppEntry>()
    private val iconCache = LruCache<String, Drawable>(120)
    private val iconExecutor = Executors.newFixedThreadPool(2)

    fun submitList(newItems: List<AppEntry>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val ctx = parent.context
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val surfaceColor = ContextCompat.getColor(ctx, R.color.emerald_surface)
        val borderColor = ContextCompat.getColor(ctx, R.color.emerald_border)
        val textPrimary = ContextCompat.getColor(ctx, R.color.emerald_text_primary)
        val textSecondary = ContextCompat.getColor(ctx, R.color.emerald_text_secondary)

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), borderColor)
            }
            layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val iconView = ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                marginEnd = dp(14)
            }
        }

        val textCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }

        val nameView = TextView(ctx).apply {
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            maxLines = 1
        }

        val pkgView = TextView(ctx).apply {
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
        }

        textCol.addView(nameView)
        textCol.addView(pkgView)

        val switchView = MaterialSwitch(ctx)

        row.addView(iconView)
        row.addView(textCol)
        row.addView(switchView)

        return AppViewHolder(row, iconView, nameView, pkgView, switchView)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val item = items[position]
        holder.boundPackage = item.packageName
        holder.nameView.text = item.label
        holder.pkgView.text = item.packageName

        val cachedIcon = iconCache.get(item.packageName)
        if (cachedIcon != null) {
            holder.iconView.setImageDrawable(cachedIcon)
        } else {
            holder.iconView.setImageResource(android.R.drawable.sym_def_app_icon)
            val pkg = item.packageName
            iconExecutor.execute {
                val loaded = try {
                    packageManager.getApplicationIcon(pkg)
                } catch (_: Exception) {
                    null
                }
                if (loaded != null) {
                    iconCache.put(pkg, loaded)
                    holder.iconView.post {
                        if (holder.boundPackage == pkg) {
                            holder.iconView.setImageDrawable(loaded)
                        }
                    }
                }
            }
        }

        holder.switchView.setOnCheckedChangeListener(null)
        holder.switchView.isChecked = item.isLocked
        holder.switchView.setOnCheckedChangeListener { _, isChecked ->
            item.isLocked = isChecked
            onToggle(item, isChecked)
        }

        holder.itemView.setOnClickListener {
            holder.switchView.isChecked = !holder.switchView.isChecked
        }
    }

    override fun getItemCount(): Int = items.size

    class AppViewHolder(
        root: LinearLayout,
        val iconView: ImageView,
        val nameView: TextView,
        val pkgView: TextView,
        val switchView: MaterialSwitch,
        var boundPackage: String? = null
    ) : RecyclerView.ViewHolder(root)
}
