package com.nova.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private var speechRecognizer: SpeechRecognizer? = null
    private var listening = false
    private lateinit var statusView: TextView
    private lateinit var listenButton: Button
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private const val AUDIO_PERMISSION_REQUEST = 501
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), AUDIO_PERMISSION_REQUEST)
        }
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
            text = "1. فعّل خدمة الوصول.\n2. افتح Instagram أو TikTok أو YouTube.\n3. اضغط ابدأ الاستماع وقل الأمر."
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
                if (listening) stopListening() else startListening()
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
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), AUDIO_PERMISSION_REQUEST)
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusView.text = "خدمة التعرف على الصوت غير متوفرة على هذا الهاتف."
            return
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    statusView.text = "كنسمع ليك... قل الأمر الآن."
                }

                override fun onBeginningOfSpeech() {
                    statusView.text = "سمعتك، كنحلل الأمر..."
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    statusView.text = "كنعالج الأمر..."
                }

                override fun onError(error: Int) {
                    if (!listening) return
                    statusView.text = "ما التقطتش الأمر، حاول مرة أخرى..."
                    listenAgain(900)
                }

                override fun onResults(results: Bundle?) {
                    if (!listening) return
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()

                    if (spoken.isNullOrBlank()) {
                        statusView.text = "ما فهمتش الصوت. عاود الأمر."
                    } else {
                        val result = PhoneActionService.instance
                            ?.executeVoiceCommand(spoken)
                            ?: "فعّل خدمة NOVA Assistant من إعدادات إمكانية الوصول أولاً."
                        statusView.text = "الأمر: $spoken\nالنتيجة: $result"
                    }
                    listenAgain(700)
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        listening = true
        listenButton.text = "إيقاف الاستماع"
        startOneRecognition()
    }

    private fun startOneRecognition() {
        if (!listening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-MA")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }

        try {
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            statusView.text = "تعذر تشغيل الميكروفون. أعد المحاولة."
            listenAgain(1200)
        }
    }

    private fun listenAgain(delay: Long) {
        if (!listening) return
        handler.postDelayed({
            if (listening) startOneRecognition()
        }, delay)
    }

    private fun stopListening() {
        listening = false
        handler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        listenButton.text = "ابدأ الاستماع"
        statusView.text = "تم إيقاف الاستماع."
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == AUDIO_PERMISSION_REQUEST &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            statusView.text = "تم منح صلاحية الميكروفون. فعّل خدمة الوصول ثم ابدأ الاستماع."
        } else if (requestCode == AUDIO_PERMISSION_REQUEST) {
            statusView.text = "خاصك تسمح باستعمال الميكروفون باش يسمع الأوامر."
        }
    }

    override fun onDestroy() {
        listening = false
        handler.removeCallbacksAndMessages(null)
        speechRecognizer?.destroy()
        speechRecognizer = null
        super.onDestroy()
    }
}
