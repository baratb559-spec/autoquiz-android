package com.example.autoquiz

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var apiKeyInput: EditText
    private lateinit var autoClickSwitch: Switch
    private lateinit var statusTv: TextView

    private var capturer: ScreenCapturer? = null
    private var flowManager: QuizFlowManager? = null
    private var overlayManager: QuizOverlayManager? = null
    private var isAutoRunning = false

    private val optionCoords = mutableMapOf(
        "A" to Pair(540f, 1050f),
        "B" to Pair(540f, 1250f),
        "C" to Pair(540f, 1450f),
        "D" to Pair(540f, 1650f)
    )

    private val overlayPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            checkAndStartCapture()
        }

    private val screenCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val apiKey = apiKeyInput.text.toString().trim()
                if (apiKey.isEmpty()) {
                    Toast.makeText(this, "Masukkan Gemini API Key dulu", Toast.LENGTH_SHORT).show()
                    return@registerForActivityResult
                }

                val serviceIntent = Intent(this, ScreenCaptureService::class.java)
                ContextCompat.startForegroundService(this, serviceIntent)

                capturer?.release()
                capturer = ScreenCapturer(applicationContext, result.resultCode, result.data!!)

                val solver = ScreenQuizReaderSolver(apiKey = apiKey)
                val enableClick = autoClickSwitch.isChecked

                flowManager = QuizFlowManager(
                    captureScreen = { capturer?.captureBitmap() },
                    solver = solver,
                    optionCoords = optionCoords,
                    autoClick = enableClick,
                    onStatusUpdate = { msg ->
                        runOnUiThread {
                            statusTv.text = "Status: $msg"
                            overlayManager?.updateStatus(msg)
                        }
                    }
                )

                overlayManager?.hide()
                overlayManager = QuizOverlayManager(
                    context = applicationContext,
                    optionCoords = optionCoords,
                    onToggleAuto = {
                        if (isAutoRunning) {
                            flowManager?.stopLoop()
                            isAutoRunning = false
                            overlayManager?.setRunningState(false)
                        } else {
                            flowManager?.startLoop(intervalMs = 1000L)
                            isAutoRunning = true
                            overlayManager?.setRunningState(true)
                        }
                    }
                ).also {
                    it.show(optionCoords)
                }

                statusTv.text = "Status: Overlay aktif. Geser marker A-D lalu tekan AUTO"
            } else {
                statusTv.text = "Status: Izin tangkap layar ditolak"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        apiKeyInput = EditText(this).apply {
            hint = "Masukkan Gemini API Key"
        }

        autoClickSwitch = Switch(this).apply {
            text = "Aktifkan Klik Otomatis (A/B/C/D)"
            isChecked = true
        }

        statusTv = TextView(this).apply {
            text = "Status: Siap"
            textSize = 15f
            setPadding(0, 24, 0, 24)
        }

        val startOverlayBtn = Button(this).apply {
            text = "Tampilkan Overlay & Mulai Tangkap Layar"
            setOnClickListener {
                if (apiKeyInput.text.toString().trim().isEmpty()) {
                    Toast.makeText(this@MainActivity, "Isi Gemini API Key terlebih dahulu", Toast.LENGTH_SHORT).show()
                } else {
                    checkAndStartCapture()
                }
            }
        }

        val accBtn = Button(this).apply {
            text = "Buka Pengaturan Aksesibilitas (Untuk Klik)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val stopAllBtn = Button(this).apply {
            text = "Matikan Semua"
            setOnClickListener {
                stopAll()
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 72, 36, 36)
            addView(apiKeyInput)
            addView(autoClickSwitch)
            addView(statusTv)
            addView(startOverlayBtn)
            addView(accBtn)
            addView(stopAllBtn)
        }

        setContentView(root)
    }

    private fun checkAndStartCapture() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            overlayPermissionLauncher.launch(intent)
            return
        }

        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun stopAll() {
        flowManager?.stopLoop()
        isAutoRunning = false
        overlayManager?.hide()
        capturer?.release()
        capturer = null
        stopService(Intent(this, ScreenCaptureService::class.java))
        statusTv.text = "Status: Dihentikan"
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAll()
    }
}
