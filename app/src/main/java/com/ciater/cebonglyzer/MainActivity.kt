@file:Suppress("DEPRECATION")
package com.ciater.cebonglyzer

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.*
import android.provider.Settings
import android.view.WindowInsets
import android.widget.*
import kotlin.math.abs

class MainActivity : Activity() {
    private lateinit var wifi: WifiManager
    private lateinit var status: TextView
    private lateinit var advice: TextView
    private lateinit var details: TextView
    private lateinit var chart: ChartView
    private var band = Band.G24
    private val handler = Handler(Looper.getMainLooper())
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = render()
    }
    private val loop = object : Runnable {
        override fun run() { scan(); handler.postDelayed(this, 35_000) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(size: Float, color: Int) = TextView(this).apply {
        textSize = size; setTextColor(color); setPadding(0, dp(8), 0, dp(8))
    }
    private fun button(label: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setTextColor(Color.BLACK)
        background = GradientDrawable().apply { setColor(color); cornerRadius = dp(14).toFloat() }
        setOnClickListener { action() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        wifi = applicationContext.getSystemService(WifiManager::class.java)
        status = text(13f, Color.LTGRAY)
        advice = text(18f, PASTEL[2])
        details = text(14f, Color.WHITE)
        chart = ChartView(this)

        val tabs = LinearLayout(this)
        val supported = listOfNotNull(
            Band.G24.takeIf { wifi.is24GHzBandSupported },
            Band.G5.takeIf { wifi.is5GHzBandSupported },
            Band.G6.takeIf { wifi.is6GHzBandSupported },
            Band.G60.takeIf { wifi.is60GHzBandSupported })
        band = supported.firstOrNull() ?: Band.G24
        supported.forEachIndexed { i, b ->
            tabs.addView(button(b.label, PASTEL[i]) { band = b; render() },
                LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
            addView(text(24f, PASTEL[1]).apply { text = "Cebong Analyzer" })
            addView(status)
            addView(tabs)
            addView(advice)
            addView(chart, LinearLayout.LayoutParams(-1, dp(240)))
            addView(button("Pindai ulang", PASTEL[3]) { scan() })
            addView(button("Buka pengaturan Lokasi", PASTEL[4]) {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            addView(details)
        }
        val root = ScrollView(this).apply { setBackgroundColor(Color.BLACK); addView(page) }
        root.setOnApplyWindowInsetsListener { v, insets ->
            val s = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(s.left, s.top, s.right, s.bottom)
            insets
        }
        setContentView(root)
        if (!allowed()) requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION), 1)
    }

    private fun allowed() = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    override fun onResume() {
        super.onResume()
        registerReceiver(receiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            Context.RECEIVER_NOT_EXPORTED)
        handler.post(loop)
    }

    override fun onPause() {
        handler.removeCallbacks(loop)
        unregisterReceiver(receiver)
        super.onPause()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        scan()
    }

    private fun scan() {
        val ok = allowed() && wifi.startScan()
        render()
        if (allowed() && !ok) status.append("\nPemindaian baru ditunda Android (batas 4x per 2 menit) atau WiFi mati.")
    }

    private fun render() {
        if (!allowed()) {
            status.text = "Izinkan Lokasi akurat (Pengaturan > Aplikasi > Cebong Analyzer > Izin)."
            return
        }
        if (!getSystemService(LocationManager::class.java).isLocationEnabled) {
            status.text = "Nyalakan Lokasi/GPS agar hasil pindai WiFi muncul."
            return
        }
        val mine = wifi.connectionInfo?.bssid
        val aps = wifi.scanResults.filter { it.frequency in band.range }.map {
            val width = when (it.channelWidth) { 1 -> 40; 2, 4 -> 80; 3 -> 160; 5 -> 320; else -> 20 }
            var center = if (width == 20 || it.centerFreq0 == 0) it.frequency else it.centerFreq0
            if (width == 160 && it.centerFreq1 != 0 && abs(it.centerFreq1 - it.frequency) <= 80)
                center = it.centerFreq1
            Ap(it.SSID.ifEmpty { "(tersembunyi)" }, it.frequency, it.level, center, width,
                if (it.channelWidth == 4) it.centerFreq1 else 0, it.BSSID == mine)
        }.sortedByDescending { it.level }

        status.text = "${aps.size} AP terlihat di ${band.label}"
        val rank = band.rank(aps)
        advice.text = if (aps.isEmpty()) "Belum ada AP terbaca di band ini, belum bisa dibandingkan."
        else if (rank.isEmpty()) "Rekomendasi kanal tidak tersedia untuk band ini."
        else "Saran (lebar 20 MHz): " + rank.take(3).joinToString("  |  ") { (f, _) ->
            val ch = band.channel(f)
            "kanal $ch ($f MHz)" + if (band == Band.G5 && ch in 52..64) " DFS" else ""
        }
        chart.show(band, aps)
        details.text = aps.joinToString("\n\n") {
            "${it.name}${if (it.mine) "  [terhubung]" else ""}\n" +
                "kanal ${band.channel(it.freq)} · ${it.freq} MHz · ${it.width} MHz · ${it.level} dBm"
        }
    }
}
