package com.kadir.phonedoctor

import android.app.Activity
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        private val BG = Color.parseColor("#0E0E0E")
        private val CARD = Color.parseColor("#1C1C1C")
        private val WHITE = Color.parseColor("#F2F2F2")
        private val GREY = Color.parseColor("#A0A0A0")
        private val GREEN = Color.parseColor("#2ECC71")
        private val YELLOW = Color.parseColor("#F1C40F")
        private val ORANGE = Color.parseColor("#FF8C1A")
        private val RED = Color.parseColor("#E4002B")
        private const val REFRESH_MS = 3000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, REFRESH_MS)
        }
    }

    private lateinit var root: LinearLayout
    private lateinit var findings: TextView
    private lateinit var tempBig: TextView
    private lateinit var tempNote: TextView
    private lateinit var batteryInfo: TextView
    private lateinit var thermalInfo: TextView
    private lateinit var memInfo: TextView
    private lateinit var memBar: ProgressBar
    private lateinit var storageInfo: TextView
    private lateinit var storageBar: ProgressBar
    private lateinit var uptimeInfo: TextView
    private lateinit var appsBox: LinearLayout
    private lateinit var usageBtn: Button

    private val density by lazy { resources.displayMetrics.density }
    private fun px(v: Int) = (v * density).toInt()

    // ---------- UI ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(BG)
            isFillViewport = true
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(24), px(16), px(40))
        }
        scroll.addView(root)
        setContentView(scroll)

        // Android 15+ draws apps edge to edge: keep content clear of the status and navigation bars.
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val (top, bottom) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val i = insets.getInsets(WindowInsets.Type.systemBars())
                i.top to i.bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetTop to insets.systemWindowInsetBottom
            }
            root.setPadding(px(16), px(24) + top, px(16), px(40) + bottom)
            insets
        }

        root.addView(text("Phone Doctor", 30f, WHITE, bold = true))
        root.addView(text("Live health check. Updates every 3 seconds.", 14f, GREY))

        val dCard = card("Diagnosis")
        findings = text("Checking…", 16f, WHITE)
        dCard.addView(findings)

        val tCard = card("Battery temperature")
        tempBig = text("--", 54f, WHITE, bold = true)
        tempNote = text("", 15f, GREY)
        batteryInfo = text("", 15f, WHITE).also { it.setPadding(0, px(8), 0, 0) }
        tCard.addView(tempBig)
        tCard.addView(tempNote)
        tCard.addView(batteryInfo)

        val thCard = card("Processor heat throttling")
        thermalInfo = text("", 16f, WHITE)
        thCard.addView(thermalInfo)

        val mCard = card("Memory (RAM)")
        memInfo = text("", 16f, WHITE)
        memBar = bar()
        mCard.addView(memInfo)
        mCard.addView(memBar)

        val sCard = card("Storage")
        storageInfo = text("", 16f, WHITE)
        storageBar = bar()
        sCard.addView(storageInfo)
        sCard.addView(storageBar)

        val uCard = card("Time since last restart")
        uptimeInfo = text("", 16f, WHITE)
        uCard.addView(uptimeInfo)

        val aCard = card("Most-used apps, last 24 hours")
        usageBtn = Button(this).apply {
            text = "Allow usage access"
            setOnClickListener { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }
        appsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        aCard.addView(appsBox)
        aCard.addView(usageBtn)

        val qCard = card("Quick fixes")
        qCard.addView(action("Battery usage: find the app draining power") {
            open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
        })
        qCard.addView(action("Storage: free up space") {
            open(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
        })
        qCard.addView(action("Apps: clear cache or uninstall") {
            open(Intent(Settings.ACTION_APPLICATION_SETTINGS))
        })
        qCard.addView(action("Play Store: update all apps") {
            open(Intent(Intent.ACTION_VIEW, Uri.parse("market://myapps")))
        })
        qCard.addView(action("Phone info and system update") {
            open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
        })

        root.addView(text(
            "Get the phone checked at a service centre right away if the back is bulging, " +
                "it smells of burning, or it gets hot while switched off.",
            13f, GREY
        ).also { it.setPadding(0, px(18), 0, 0) })
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
        loadApps()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun text(s: String, sizeSp: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = sizeSp
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setLineSpacing(0f, 1.15f)
        }

    private fun card(title: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(14), px(16), px(16))
            background = GradientDrawable().apply {
                setColor(CARD)
                cornerRadius = px(14).toFloat()
            }
        }
        c.addView(text(title, 13f, GREY, bold = true).also { it.setPadding(0, 0, 0, px(6)) })
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = px(14) }
        root.addView(c, lp)
        return c
    }

    private fun bar() = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100
        setPadding(0, px(8), 0, 0)
    }

    private fun action(label: String, onClick: () -> Unit) = text("›  $label", 16f, WHITE).apply {
        setPadding(0, px(12), 0, px(12))
        setOnClickListener { onClick() }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun tint(p: ProgressBar, usedPct: Int) {
        val col = when {
            usedPct >= 90 -> RED
            usedPct >= 80 -> ORANGE
            else -> GREEN
        }
        p.progress = usedPct
        p.progressTintList = ColorStateList.valueOf(col)
    }

    private fun fmt(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024 * 1024)
        return if (gb >= 1) String.format(Locale.US, "%.1f GB", gb)
        else String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024))
    }

    // ---------- Checks ----------

    private fun refresh() {
        val issues = mutableListOf<String>()
        checkBattery(issues)
        checkThermal(issues)
        checkMemory(issues)
        checkStorage(issues)
        checkUptime(issues)

        if (issues.isEmpty()) {
            findings.text = "Nothing wrong right now. If it froze or crashed recently, check the " +
                "most-used apps below. One you barely remember using is a likely cause."
            findings.setTextColor(GREEN)
        } else {
            findings.text = issues.joinToString("\n\n") { "•  $it" }
            findings.setTextColor(WHITE)
        }
    }

    private fun checkBattery(issues: MutableList<String>) {
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return

        val raw = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val health = b.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)
        val voltage = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0

        if (raw != Int.MIN_VALUE) {
            val c = raw / 10f
            tempBig.text = String.format(Locale.US, "%.1f °C", c)
            val (col, note) = when {
                c >= 45 -> RED to "Too hot. Stop using it, unplug it and let it cool down."
                c >= 41 -> ORANGE to "Hot. Close heavy apps and stop charging for now."
                c >= 37 -> YELLOW to "Warm. Normal while charging, gaming or using the camera."
                else -> GREEN to "Normal."
            }
            tempBig.setTextColor(col)
            tempNote.text = note
            if (c >= 41) {
                issues += String.format(Locale.US, "Battery is at %.0f °C. ", c) +
                    if (plugged) "Unplug it, and don't use the phone while it charges. Use the original charger."
                    else "Close games, camera and navigation, and take off the case."
            }
        }

        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val statusTxt = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING,
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val healthTxt = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_COLD -> "Too cold"
            else -> "Unknown"
        }
        batteryInfo.text = "Level ${if (pct >= 0) "$pct%" else "?"}   ·   $statusTxt\n" +
            "Health: $healthTxt   ·   ${String.format(Locale.US, "%.2f V", voltage / 1000f)}"

        when (health) {
            BatteryManager.BATTERY_HEALTH_OVERHEAT ->
                issues += "Android reports the battery is overheating. Turn the phone off for 15 minutes."
            BatteryManager.BATTERY_HEALTH_DEAD,
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE,
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE ->
                issues += "Android reports a battery fault ($healthTxt). Get the battery checked at a service centre."
        }
    }

    private fun checkThermal(issues: MutableList<String>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            thermalInfo.text = "Needs Android 10 or newer."
            return
        }
        val pm = getSystemService(PowerManager::class.java)
        val s = pm.currentThermalStatus
        val names = arrayOf("None", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown")
        val name = names.getOrElse(s) { "Unknown" }
        thermalInfo.text = when {
            s <= PowerManager.THERMAL_STATUS_NONE -> "None. Running at full speed."
            s == PowerManager.THERMAL_STATUS_LIGHT -> "Light. Slightly slowed to stay cool."
            else -> "$name. The processor is being slowed down because it's hot."
        }
        thermalInfo.setTextColor(
            when {
                s >= PowerManager.THERMAL_STATUS_SEVERE -> RED
                s >= PowerManager.THERMAL_STATUS_MODERATE -> ORANGE
                else -> WHITE
            }
        )
        if (s >= PowerManager.THERMAL_STATUS_MODERATE) {
            issues += "Android is slowing the processor to cool it down ($name). That causes lag and freezing. Let it cool before heavy use."
        }
    }

    private fun checkMemory(issues: MutableList<String>) {
        val am = getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        if (mi.totalMem <= 0) return
        val used = ((mi.totalMem - mi.availMem) * 100 / mi.totalMem).toInt()
        memInfo.text = "${fmt(mi.availMem)} free of ${fmt(mi.totalMem)}  ($used% used)"
        tint(memBar, used)
        if (mi.lowMemory || mi.availMem < mi.totalMem * 0.15) {
            issues += "Memory is nearly full. Close apps you aren't using. Too many apps running in the background cause freezing and crashes."
        }
    }

    private fun checkStorage(issues: MutableList<String>) {
        val st = StatFs(Environment.getDataDirectory().path)
        val total = st.totalBytes
        val free = st.availableBytes
        if (total <= 0) return
        val used = ((total - free) * 100 / total).toInt()
        storageInfo.text = "${fmt(free)} free of ${fmt(total)}  ($used% used)"
        tint(storageBar, used)
        if (free < total * 0.15) {
            issues += "Only ${fmt(free)} storage left. Below about 15% free, apps crash and the phone slows down. Delete old videos, WhatsApp media and unused apps."
        }
    }

    private fun checkUptime(issues: MutableList<String>) {
        val mins = SystemClock.elapsedRealtime() / 60000
        val days = mins / (60 * 24)
        val hours = (mins / 60) % 24
        uptimeInfo.text = when {
            days > 0 -> "$days day${if (days == 1L) "" else "s"}, $hours h"
            else -> "$hours h ${mins % 60} min"
        }
        uptimeInfo.setTextColor(if (days >= 3) ORANGE else WHITE)
        if (days >= 3) {
            issues += "Not restarted for $days days. Restarting clears stuck processes that cause heat and freezing."
        }
    }

    // ---------- App usage ----------

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun loadApps() {
        appsBox.removeAllViews()
        if (!hasUsageAccess()) {
            usageBtn.visibility = View.VISIBLE
            appsBox.addView(text(
                "Allow usage access to see which apps you used most. Tap the button, find " +
                    "Phone Doctor in the list and switch it on.",
                14f, GREY
            ))
            return
        }
        usageBtn.visibility = View.GONE

        val usm = getSystemService(UsageStatsManager::class.java)
        val end = System.currentTimeMillis()
        val start = end - 24L * 60 * 60 * 1000
        val top = usm.queryAndAggregateUsageStats(start, end).values
            .filter { it.totalTimeInForeground > 60_000 && it.packageName != packageName }
            .sortedByDescending { it.totalTimeInForeground }
            .take(8)

        if (top.isEmpty()) {
            appsBox.addView(text("No app use recorded yet.", 14f, GREY))
            return
        }
        for (u in top) {
            val label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(u.packageName, 0)).toString()
            } catch (e: Exception) {
                u.packageName
            }
            val m = u.totalTimeInForeground / 60000
            val row = text("$label   ·   ${m / 60}h ${m % 60}m", 16f, WHITE).apply {
                setPadding(0, px(10), 0, px(10))
                setOnClickListener {
                    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${u.packageName}")))
                }
            }
            appsBox.addView(row)
        }
        appsBox.addView(text(
            "Tap an app to open its settings. From there you can force stop it, clear its cache or uninstall it.",
            13f, GREY
        ))
    }
}
