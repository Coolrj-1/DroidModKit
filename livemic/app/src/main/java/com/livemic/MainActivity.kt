package com.livemic

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var pinView: TextView
    private lateinit var ip: EditText
    private lateinit var pin: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 36, 28, 24) }
        box.addView(TextView(this).apply { text = "LiveMic"; textSize = 30f })
        box.addView(TextView(this).apply {
            text = "Local Wi-Fi audio intercom. Activate only with everyone's knowledge and consent."
        })
        status = TextView(this).apply { text = "Stopped"; textSize = 16f }
        box.addView(status)
        box.addView(TextView(this).apply { text = "SENDER — Realme XT" })
        pinView = TextView(this).apply { text = "Pairing PIN appears after starting." }
        box.addView(pinView)
        box.addView(Button(this).apply { text = "Start microphone"; setOnClickListener { startMic() } })
        box.addView(Button(this).apply {
            text = "Stop microphone"
            setOnClickListener {
                stopService(Intent(this@MainActivity, MicStreamService::class.java))
                status.text = "Microphone stopped"
            }
        })
        box.addView(TextView(this).apply { text = "RECEIVER — Realme GT Neo 3" })
        ip = EditText(this).apply { hint = "Sender IP address" }
        pin = EditText(this).apply { hint = "6-digit pairing PIN"; inputType = InputType.TYPE_CLASS_NUMBER }
        box.addView(ip); box.addView(pin)
        box.addView(Button(this).apply {
            text = "Connect and listen"
            setOnClickListener { connect() }
        })
        box.addView(Button(this).apply {
            text = "Disconnect"
            setOnClickListener { AudioReceiver.stop(); status.text = "Disconnected" }
        })
        setContentView(ScrollView(this).apply { addView(box) })
    }

    private fun startMic() {
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) required.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = required.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 11)
            return
        }
        ContextCompat.startForegroundService(this, Intent(this, MicStreamService::class.java))
        window.decorView.postDelayed({
            pinView.text = "Sender PIN: ${getSharedPreferences("livemic", MODE_PRIVATE).getString("pin", "Preparing…")} | Port: 38471"
            status.text = "Microphone active — persistent notification is shown."
        }, 700)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 11 && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startMic()
    }

    private fun connect() {
        val host = ip.text.toString().trim()
        val code = pin.text.toString().trim()
        if (host.isBlank() || code.length != 6) { status.text = "Enter sender IP and 6-digit PIN."; return }
        status.text = "Connecting…"
        thread {
            val ok = AudioReceiver.connect(host, 38471, code)
            runOnUiThread { status.text = if (ok) "Connected — audio playing" else "Connection failed" }
        }
    }
}
