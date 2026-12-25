package com.nova.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class VoiceCommandService : Service() {

    companion object {
        const val ACTION_START = "com.nova.assistant.action.START"
        private const val CHANNEL_ID = "nova_voice_control"
        private const val NOTIFICATION_ID = 7101

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var latestResult: String = ""
    }

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var shouldListen = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForegroundService()
        isRunning = true
        shouldListen = true
        ensureRecognizer()
        startRecognition()
        return START_STICKY
    }

    private fun startAsForegroundService() {
        val openApp = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = buildNotification(pendingIntent)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NOVA voice control",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when NOVA Assistant is listening for voice commands."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(pendingIntent: PendingIntent): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("NOVA ASSISTANT")
            .setContentText("الاستماع الصوتي يعمل. أوقفه من داخل التطبيق.")
            .setContentIntent(pendingIntent)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .build()
    }

    private fun ensureRecognizer() {
        if (recognizer != null) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            latestResult = "خدمة التعرف على الصوت غير متوفرة."
            stopSelf()
            return
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                latestResult = "NOVA يستمع للأوامر..."
            }

            override fun onBeginningOfSpeech() {
                latestResult = "سمعتك، كنحلل الأمر..."
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                latestResult = "كنعالج الأمر..."
            }

            override fun onError(error: Int) {
                if (!shouldListen) return
                latestResult = "ما التقطتش الأمر، حاول مرة أخرى."
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    stopSelf()
                } else {
                    listenAgain(1000)
                }
            }

            override fun onResults(results: Bundle?) {
                if (!shouldListen) return
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()

                if (!spoken.isNullOrBlank()) {
                    val outcome = PhoneActionService.instance
                        ?.executeVoiceCommand(spoken)
                        ?: "فعّل خدمة NOVA Assistant Actions من إعدادات إمكانية الوصول."
                    latestResult = "الأمر: " + spoken + "\nالنتيجة: " + outcome
                } else {
                    latestResult = "ما فهمتش الأمر. عاود قوله."
                }
                listenAgain(700)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startRecognition() {
        if (!shouldListen) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-MA")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }

        try {
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            latestResult = "تعذر تشغيل التعرف على الصوت."
            listenAgain(1200)
        }
    }

    private fun listenAgain(delay: Long) {
        if (!shouldListen) return
        handler.postDelayed({
            if (shouldListen) startRecognition()
        }, delay)
    }

    override fun onDestroy() {
        shouldListen = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
