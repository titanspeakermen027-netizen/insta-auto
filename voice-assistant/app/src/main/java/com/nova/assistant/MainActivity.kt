package com.nova.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var listenButton: Button
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private const val PERMISSION_REQUEST = 501
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        syncListeningState()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 32)
            setBackgroundColor(Color.rgb(12, 13, 20))
        }

        val title = TextView(this).apply {
            text = "NOVA ASSISTANT"
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "تحكم في الفيديوهات بصوتك"
            textSize = 16f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 24)
        }

        statusView = TextView(this).apply {
            text = "1. اسمح باستعمال الميكروفون.\n2. فعّل خدمة الوصول.\n3. ابدأ الاستماع ثم افتح تطبيق الفيديو وقل الأمر."
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(12, 20, 12, 20)
        }

        val accessibilityButton = Button(this).apply {
            text = "تفعيل صلاحية التحكم بالشاشة"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        listenButton = Button(this).apply {
            text = "ابدأ الاستماع"
            setOnClickListener {
                if (VoiceCommandService.isRunning) {
                    stopListening()
                } else {
                    startListening()
                }
            }
        }

        val commands = TextView(this).apply {
            text = "الأوامر الحالية:\n❤️ «دير قلب» أو «دير لايك»\n⬆️ «قلب الفيديو» أو «الفيديو التالي»\n↩️ «رجع»"
            textSize = 15f
            setTextColor(Color.rgb(205, 205, 220))
            gravity = Gravity.CENTER
            setPadding(8, 28, 8, 8)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusView, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(accessibilityButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(listenButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        root.addView(commands, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun startListening() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
        ) {
            requestPermissions(permissions.toTypedArray(), PERMISSION_REQUEST)
            return
        }

        val serviceIntent = Intent(this, VoiceCommandService::class.java)
            .setAction(VoiceCommandService.ACTION_START)

        try {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            statusView.text = "بدأ الاستماع في الخلفية. تقدر تخرج من التطبيق وتستعمل الفيديو."
            listenButton.text = "إيقاف الاستماع"
            handler.postDelayed({ syncListeningState() }, 700)
        } catch (_: Exception) {
            statusView.text = "تعذر تشغيل خدمة الاستماع. تحقق من الصلاحيات."
        }
    }

    private fun stopListening() {
        stopService(Intent(this, VoiceCommandService::class.java))
        listenButton.text = "ابدأ الاستماع"
        statusView.text = "تم إيقاف الاستماع."
    }

    private fun syncListeningState() {
        val active = VoiceCommandService.isRunning
        listenButton.text = if (active) "إيقاف الاستماع" else "ابدأ الاستماع"
        if (active && VoiceCommandService.latestResult.isNotBlank()) {
            statusView.text = VoiceCommandService.latestResult
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST) {
            val audioGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (audioGranted) {
                startListening()
            } else {
                statusView.text = "خاصك تسمح باستعمال الميكروفون باش يسمع الأوامر."
            }
        }
    }
}
