package com.example.learnkotlin

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var store: SecurityStore
    private lateinit var adapter: AppListAdapter
    private val allApps = mutableListOf<AppEntry>()
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private var isGateVerified = false
    private var currentQuery = ""

    private lateinit var headerView: LinearLayout
    private lateinit var statusPill: TextView
    private lateinit var permissionCard: LinearLayout
    private lateinit var usagePermBtn: TextView
    private lateinit var overlayPermBtn: TextView
    private lateinit var protectionSwitch: MaterialSwitch
    private lateinit var biometricSwitch: MaterialSwitch
    private lateinit var biometricSubtitle: TextView
    private lateinit var pinMethodChip: TextView
    private lateinit var patternMethodChip: TextView
    private lateinit var pinActionBtn: TextView
    private lateinit var patternActionBtn: TextView
    private lateinit var appsCountView: TextView

    private val setupLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "Security credential updated", Toast.LENGTH_SHORT).show()
            refreshUiState()
        }
    }

    private val selfGateLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            isGateVerified = true
        } else {
            finish()
        }
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        syncServiceState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeToEdgeHelper.enable(this)
        store = SecurityStore(this)

        if (store.hasAnyCredential() && !isGateVerified) {
            selfGateLauncher.launch(LockScreenActivity.createSelfGateIntent(this))
        } else {
            isGateVerified = true
        }

        buildDashboardUi()
        loadInstalledAppsAsync()
    }

    override fun onResume() {
        super.onResume()
        refreshUiState()
        syncServiceState()
    }

    override fun onDestroy() {
        bgExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun buildDashboardUi() {
        val bgColor = ContextCompat.getColor(this, R.color.emerald_bg)
        val surfaceColor = ContextCompat.getColor(this, R.color.emerald_surface)
        val elevatedColor = ContextCompat.getColor(this, R.color.emerald_surface_elevated)
        val borderColor = ContextCompat.getColor(this, R.color.emerald_border)
        val primaryColor = ContextCompat.getColor(this, R.color.emerald_primary)
        val textPrimary = ContextCompat.getColor(this, R.color.emerald_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.emerald_text_secondary)

        headerView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT
            )
        }

        // Header
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }

        val headerTitles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        headerTitles.addView(TextView(this).apply {
            text = "Emerald Secure"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        })

        headerTitles.addView(TextView(this).apply {
            text = "Professional App Lock"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        })

        statusPill = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }

        headerRow.addView(headerTitles)
        headerRow.addView(statusPill)
        headerView.addView(headerRow)

        // Permissions Card
        permissionCard = createCard(surfaceColor, borderColor).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }

        permissionCard.addView(TextView(this).apply {
            text = "Permissions Needed for Background Lock"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(0, 0, 0, dp(4))
        })
        permissionCard.addView(TextView(this).apply {
            text = "Grant these so Emerald Secure can lock other apps on your phone."
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, 0, dp(12))
        })

        val permBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        usagePermBtn = createPillButton("Usage Access", elevatedColor, primaryColor, borderColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }

        overlayPermBtn = createPillButton("Overlay Access", elevatedColor, primaryColor, borderColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val uri = Uri.parse("package:$packageName")
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, uri))
            }
        }

        permBtnRow.addView(usagePermBtn)
        permBtnRow.addView(overlayPermBtn)
        permissionCard.addView(permBtnRow)
        headerView.addView(permissionCard)

        // Security Controls Card
        val securityCard = createCard(surfaceColor, borderColor).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16)
            }
        }

        // Master Protection Toggle
        val protectionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        val protTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        protTextCol.addView(TextView(this).apply {
            text = "App Lock Protection"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        })
        protTextCol.addView(TextView(this).apply {
            text = "Monitor & lock selected apps"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        protectionSwitch = MaterialSwitch(this).apply {
            setOnCheckedChangeListener { switchView, isChecked ->
                if (isChecked && !store.hasAnyCredential()) {
                    switchView.isChecked = false
                    Toast.makeText(
                        this@MainActivity,
                        "Set a PIN or Pattern first",
                        Toast.LENGTH_SHORT
                    ).show()
                    setupLauncher.launch(
                        SetupAuthActivity.createIntent(this@MainActivity, AuthMethod.PIN)
                    )
                    return@setOnCheckedChangeListener
                }
                store.isProtectionEnabled = isChecked
                if (isChecked) {
                    requestNotificationsIfNeeded()
                    if (!hasUsageStatsPermission() || !Settings.canDrawOverlays(this@MainActivity)) {
                        Toast.makeText(
                            this@MainActivity,
                            "Grant Usage Access & Overlay Access above to lock apps",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                refreshUiState()
                syncServiceState()
            }
        }
        protectionRow.addView(protTextCol)
        protectionRow.addView(protectionSwitch)
        securityCard.addView(protectionRow)

        // Biometrics Toggle
        val bioRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(14))
        }
        val bioTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        bioTextCol.addView(TextView(this).apply {
            text = "Biometric Unlock"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        })
        biometricSubtitle = TextView(this).apply {
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        bioTextCol.addView(biometricSubtitle)

        biometricSwitch = MaterialSwitch(this).apply {
            setOnCheckedChangeListener { switchView, isChecked ->
                if (isChecked && !BiometricHelper.isAvailable(this@MainActivity)) {
                    switchView.isChecked = false
                    Toast.makeText(
                        this@MainActivity,
                        "No biometrics enrolled on this device",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnCheckedChangeListener
                }
                store.isBiometricEnabled = isChecked
            }
        }
        bioRow.addView(bioTextCol)
        bioRow.addView(biometricSwitch)
        securityCard.addView(bioRow)

        // Default Auth Method Selector
        securityCard.addView(TextView(this).apply {
            text = "Primary Unlock Method"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, 0, dp(8))
        })

        val methodRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(14))
        }

        pinMethodChip = TextView(this).apply {
            text = "PIN"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                if (!store.hasPin()) {
                    setupLauncher.launch(SetupAuthActivity.createIntent(this@MainActivity, AuthMethod.PIN))
                } else {
                    store.preferredAuthMethod = AuthMethod.PIN
                    refreshUiState()
                }
            }
        }

        patternMethodChip = TextView(this).apply {
            text = "Pattern"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!store.hasPattern()) {
                    setupLauncher.launch(SetupAuthActivity.createIntent(this@MainActivity, AuthMethod.PATTERN))
                } else {
                    store.preferredAuthMethod = AuthMethod.PATTERN
                    refreshUiState()
                }
            }
        }

        methodRow.addView(pinMethodChip)
        methodRow.addView(patternMethodChip)
        securityCard.addView(methodRow)

        // Credential Setup + Test Buttons
        val credRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        pinActionBtn = createPillButton("Set PIN", elevatedColor, primaryColor, borderColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                setupLauncher.launch(SetupAuthActivity.createIntent(this@MainActivity, AuthMethod.PIN))
            }
        }

        patternActionBtn = createPillButton("Set Pattern", elevatedColor, primaryColor, borderColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                setupLauncher.launch(SetupAuthActivity.createIntent(this@MainActivity, AuthMethod.PATTERN))
            }
        }

        val testBtn = createPillButton("Test Lock", primaryColor, bgColor, primaryColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!store.hasAnyCredential()) {
                    Toast.makeText(this@MainActivity, "Set PIN or Pattern first", Toast.LENGTH_SHORT).show()
                } else {
                    startActivity(LockScreenActivity.createSelfGateIntent(this@MainActivity))
                }
            }
        }

        credRow.addView(pinActionBtn)
        credRow.addView(patternActionBtn)
        credRow.addView(testBtn)
        securityCard.addView(credRow)
        headerView.addView(securityCard)

        // Apps Section Header
        val appsHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(10))
        }
        appsHeaderRow.addView(TextView(this).apply {
            text = "Protected Apps"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        appsCountView = TextView(this).apply {
            text = "Loading..."
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        appsHeaderRow.addView(appsCountView)
        headerView.addView(appsHeaderRow)

        // Search Input
        val searchBox = EditText(this).apply {
            hint = "Search installed apps..."
            setHintTextColor(ContextCompat.getColor(this@MainActivity, R.color.emerald_text_muted))
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            isSingleLine = true
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), borderColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    currentQuery = s?.toString().orEmpty()
                    filterApps(currentQuery)
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        headerView.addView(searchBox)

        // RecyclerView with ConcatAdapter (Header + App List)
        adapter = AppListAdapter(packageManager) { entry, locked ->
            store.setPackageLocked(entry.packageName, locked)
            updateAppsCount()
        }

        val headerAdapter = HeaderAdapter(headerView)
        val recycler = RecyclerView(this).apply {
            setBackgroundColor(bgColor)
            clipToPadding = false
            setPadding(dp(20), dp(20), dp(20), dp(28))
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = ConcatAdapter(headerAdapter, adapter)
        }
        EdgeToEdgeHelper.applySystemBarInsets(recycler)
        setContentView(recycler)
    }

    private fun loadInstalledAppsAsync() {
        bgExecutor.execute {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = packageManager.queryIntentActivities(mainIntent, 0)
            val lockedSet = store.getLockedPackages()

            val seen = HashSet<String>()
            val loaded = ArrayList<AppEntry>(resolved.size)

            for (info in resolved) {
                val pkg = info.activityInfo.packageName ?: continue
                if (pkg == packageName || !seen.add(pkg)) continue
                val label = info.loadLabel(packageManager)?.toString() ?: pkg
                loaded.add(AppEntry(pkg, label, lockedSet.contains(pkg)))
            }

            loaded.sortWith(compareByDescending<AppEntry> { it.isLocked }.thenBy { it.label.lowercase() })

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                allApps.clear()
                allApps.addAll(loaded)
                filterApps(currentQuery)
                updateAppsCount()
            }
        }
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            adapter.submitList(allApps)
        } else {
            adapter.submitList(allApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            })
        }
    }

    private fun updateAppsCount() {
        val count = store.getLockedPackages().size
        appsCountView.text = "$count locked"
    }

    private fun refreshUiState() {
        val primaryColor = ContextCompat.getColor(this, R.color.emerald_primary)
        val surfaceColor = ContextCompat.getColor(this, R.color.emerald_surface)
        val elevatedColor = ContextCompat.getColor(this, R.color.emerald_surface_elevated)
        val borderColor = ContextCompat.getColor(this, R.color.emerald_border)
        val textSecondary = ContextCompat.getColor(this, R.color.emerald_text_secondary)
        val bgColor = ContextCompat.getColor(this, R.color.emerald_bg)
        val warningColor = ContextCompat.getColor(this, R.color.emerald_warning)

        val hasUsage = hasUsageStatsPermission()
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasCred = store.hasAnyCredential()
        val active = store.isProtectionEnabled && hasCred && hasUsage && hasOverlay
        val needsPerm = store.isProtectionEnabled && hasCred && (!hasUsage || !hasOverlay)

        statusPill.text = when {
            active -> "ACTIVE"
            needsPerm -> "SETUP PERMS"
            else -> "PAUSED"
        }
        statusPill.setTextColor(if (active) bgColor else warningColor)
        statusPill.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(if (active) primaryColor else elevatedColor)
            if (!active) setStroke(dp(1), warningColor)
        }

        protectionSwitch.setOnCheckedChangeListener(null)
        protectionSwitch.isChecked = store.isProtectionEnabled
        protectionSwitch.setOnCheckedChangeListener { switchView, isChecked ->
            if (isChecked && !store.hasAnyCredential()) {
                switchView.isChecked = false
                Toast.makeText(this, "Set a PIN or Pattern first", Toast.LENGTH_SHORT).show()
                setupLauncher.launch(SetupAuthActivity.createIntent(this, AuthMethod.PIN))
                return@setOnCheckedChangeListener
            }
            store.isProtectionEnabled = isChecked
            if (isChecked) {
                requestNotificationsIfNeeded()
                if (!hasUsageStatsPermission() || !Settings.canDrawOverlays(this)) {
                    Toast.makeText(
                        this,
                        "Grant Usage Access & Overlay Access above to lock apps",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            refreshUiState()
            syncServiceState()
        }

        val bioAvailable = BiometricHelper.isAvailable(this)
        biometricSubtitle.text = if (bioAvailable) {
            "Fingerprint or Face unlock"
        } else {
            "Not enrolled on this device"
        }
        biometricSwitch.isEnabled = bioAvailable
        biometricSwitch.setOnCheckedChangeListener(null)
        biometricSwitch.isChecked = bioAvailable && store.isBiometricEnabled
        biometricSwitch.setOnCheckedChangeListener { _, isChecked ->
            store.isBiometricEnabled = isChecked
        }

        val isPinPreferred = store.preferredAuthMethod == AuthMethod.PIN
        styleChip(pinMethodChip, isPinPreferred, primaryColor, surfaceColor, borderColor, bgColor, textSecondary)
        styleChip(patternMethodChip, !isPinPreferred, primaryColor, surfaceColor, borderColor, bgColor, textSecondary)

        pinActionBtn.text = if (store.hasPin()) "Change PIN" else "Set PIN"
        patternActionBtn.text = if (store.hasPattern()) "Change Pattern" else "Set Pattern"

        permissionCard.visibility = if (hasUsage && hasOverlay) View.GONE else View.VISIBLE
        usagePermBtn.visibility = if (hasUsage) View.GONE else View.VISIBLE
        overlayPermBtn.visibility = if (hasOverlay) View.GONE else View.VISIBLE
    }

    private fun styleChip(
        chip: TextView,
        selected: Boolean,
        primaryColor: Int,
        surfaceColor: Int,
        borderColor: Int,
        bgColor: Int,
        textSecondary: Int
    ) {
        chip.setTextColor(if (selected) bgColor else textSecondary)
        chip.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (selected) primaryColor else surfaceColor)
            setStroke(dp(1), if (selected) primaryColor else borderColor)
        }
    }

    private fun syncServiceState() {
        val shouldRun = store.isProtectionEnabled &&
            store.hasAnyCredential() &&
            hasUsageStatsPermission()

        val serviceIntent = Intent(this, AppLockService::class.java)
        if (shouldRun) {
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            stopService(serviceIntent)
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun createCard(bg: Int, stroke: Int): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(bg)
                setStroke(dp(1), stroke)
            }
        }

    private fun createPillButton(label: String, bg: Int, fg: Int, stroke: Int): TextView =
        TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(bg)
                setStroke(dp(1), stroke)
            }
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private class HeaderAdapter(
        private val view: View
    ) : RecyclerView.Adapter<HeaderAdapter.VH>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH = VH(view)
        override fun onBindViewHolder(holder: VH, position: Int) {}
        override fun getItemCount(): Int = 1
        class VH(v: View) : RecyclerView.ViewHolder(v)
    }
}
