package com.example.vibecontrol

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {
    private lateinit var vibrator: Vibrator
    private lateinit var status: TextView
    private lateinit var updateButton: Button
    private var downloadId: Long = -1L

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != downloadId) return

            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val uri = manager.getUriForDownloadedFile(downloadId)
            if (uri != null) {
                if (!packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(
                        this@MainActivity,
                        "Allow installs from this app, then tap Download Update again.",
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")
                        )
                    )
                    return
                }

                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(install)
            } else {
                Toast.makeText(this@MainActivity, "Download failed. Try again.", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }

        buildUi()

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(downloadReceiver, filter)
        }

        checkForUpdate(showCurrent = false)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 42, 28, 28)
            setBackgroundColor(Color.rgb(17, 16, 25))
        }

        fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, 8, 0, 8)
            }

        root.addView(text("GOOD VIBES", 25f, Color.WHITE, true))
        root.addView(text("Simple vibration. Your controls.", 14f, Color.LTGRAY))

        status = text("Ready", 14f, Color.rgb(190, 180, 220))
        root.addView(status)

        root.addView(text("Intensity", 15f, Color.WHITE, true))
        val strength = SeekBar(this).apply {
            max = 100
            progress = 70
        }
        root.addView(
            strength,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val durationLabel = text("Pulse length: 300 ms", 15f)
        root.addView(durationLabel)

        val duration = SeekBar(this).apply {
            max = 900
            progress = 250
        }
        duration.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                durationLabel.text = "Pulse length: ${progress + 50} ms"
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        root.addView(
            duration,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        fun button(label: String, action: () -> Unit) {
            root.addView(
                Button(this).apply {
                    text = label
                    setOnClickListener { action() }
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 8 }
            )
        }

        button("VIBRATE") {
            val milliseconds = duration.progress + 50L
            val amplitude = (strength.progress * 255 / 100).coerceIn(1, 255)
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createOneShot(milliseconds, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(milliseconds)
            }
            status.text = "Vibrating · ${milliseconds} ms"
        }

        button("HEARTBEAT") {
            val timings = longArrayOf(0, 110, 130, 110, 550)
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        timings,
                        intArrayOf(0, 220, 0, 220, 0),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
            status.text = "Heartbeat pattern"
        }

        button("STOP") {
            vibrator.cancel()
            status.text = "Stopped"
        }

        root.addView(
            text("UPDATES", 16f, Color.WHITE, true).apply {
                setPadding(0, 30, 0, 4)
            }
        )

        updateButton = Button(this).apply {
            text = "Check for Updates"
            setOnClickListener { checkForUpdate(showCurrent = true) }
        }
        root.addView(
            updateButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(text("Version ${BuildConfig.VERSION_NAME}", 12f, Color.GRAY))
        setContentView(root)
    }

    private fun checkForUpdate(showCurrent: Boolean) {
        updateButton.isEnabled = false
        updateButton.text = "Checking…"

        Thread {
            try {
                val connection = URL(
                    "https://api.github.com/repos/onlinestorefront365/Good-Vibes/releases/latest"
                ).openConnection() as HttpURLConnection

                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.connectTimeout = 8000
                connection.readTimeout = 8000

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()

                val json = JSONObject(body)
                val tag = json.optString("tag_name").removePrefix("v")
                val assets = json.optJSONArray("assets") ?: throw IllegalStateException("No release assets")
                var apkUrl: String? = null

                for (index in 0 until assets.length()) {
                    val asset = assets.getJSONObject(index)
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }

                val newer = compareVersions(tag, BuildConfig.VERSION_NAME) > 0
                runOnUiThread {
                    updateButton.isEnabled = true
                    if (newer && apkUrl != null) {
                        updateButton.text = "Download Update · v$tag"
                        updateButton.setOnClickListener { downloadUpdate(apkUrl, tag) }
                        status.text = "Update available: v$tag"
                    } else {
                        updateButton.text = "Check for Updates"
                        updateButton.setOnClickListener { checkForUpdate(showCurrent = true) }
                        if (showCurrent) {
                            Toast.makeText(this, "You're up to date.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    updateButton.isEnabled = true
                    updateButton.text = "Check for Updates"
                    updateButton.setOnClickListener { checkForUpdate(showCurrent = true) }
                    if (showCurrent) {
                        Toast.makeText(
                            this,
                            "Couldn't check for updates. Check your connection.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }.start()
    }

    private fun downloadUpdate(url: String, version: String) {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Good Vibes update")
            .setDescription("Downloading version $version")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(this, "updates", "good-vibes-$version.apk")

        downloadId = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        Toast.makeText(this, "Update downloading…", Toast.LENGTH_SHORT).show()
    }

    private fun compareVersions(first: String, second: String): Int {
        val a = first.split('.').map { it.toIntOrNull() ?: 0 }
        val b = second.split('.').map { it.toIntOrNull() ?: 0 }

        for (index in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
            if (difference != 0) return difference
        }
        return 0
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(downloadReceiver)
        } catch (_: Exception) {
            // Receiver may already have been unregistered by the system.
        }
    }
}
