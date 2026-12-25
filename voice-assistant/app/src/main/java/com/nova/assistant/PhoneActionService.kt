package com.nova.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class PhoneActionService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: PhoneActionService? = null
            private set

        private val supportedPackages = setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.google.android.youtube"
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Commands are only executed after the user speaks them in the app.
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun executeVoiceCommand(spokenText: String): String {
        val command = normalize(spokenText)

        return when {
            containsAny(command, listOf(
                "قلب الفيديو",
                "قلب لفيديو",
                "الفيديو التالي",
                "الفيديو اللي بعده",
                "الفيديو الموالي",
                "بدل الفيديو",
                "next video"
            )) -> swipeToNextVideo()

            containsAny(command, listOf(
                "دير قلب",
                "دير لايك",
                "حط قلب",
                "حط لايك",
                "لايك",
                "اعجاب",
                "اعجبني",
                "like",
                "heart"
            )) -> likeCurrentVideo()

            containsAny(command, listOf("رجع", "رجوع", "للخلف", "back")) -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
                "نفذت أمر الرجوع."
            }

            else -> "الأمر غير موجود في النسخة الحالية: $spokenText"
        }
    }

    private fun likeCurrentVideo(): String {
        val root = rootInActiveWindow ?: return "افتح فيديو أولاً ثم أعد الأمر."
        val packageName = root.packageName?.toString() ?: ""
        if (packageName !in supportedPackages) {
            return "الأمر يعمل حالياً داخل Instagram أو TikTok أو YouTube."
        }

        val match = findLikeNode(root)
        if (match != null) {
            if (match.alreadyLiked) return "الفيديو عليه إعجاب بالفعل."
            clickNode(match.node)
            return "ضغطت على زر الإعجاب."
        }

        return if (doubleTapVideoArea()) {
            "لم أجد زر الإعجاب؛ أرسلت نقرتين إلى وسط الفيديو."
        } else {
            "تعذر تنفيذ النقرتين على الشاشة."
        }
    }

    private fun swipeToNextVideo(): String {
        val root = rootInActiveWindow ?: return "افتح تطبيق فيديو أولاً."
        val packageName = root.packageName?.toString() ?: ""
        if (packageName !in supportedPackages) {
            return "السحب يعمل حالياً داخل Instagram أو TikTok أو YouTube."
        }

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * 0.82f
        val endY = metrics.heightPixels * 0.24f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 380))
            .build()

        return if (dispatchGesture(gesture, null, null)) {
            "سحبت للأعلى للانتقال إلى الفيديو التالي."
        } else {
            "لم يقبل Android إيماءة السحب."
        }
    }

    private fun doubleTapVideoArea(): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val y = metrics.heightPixels * 0.43f
        val firstTap = Path().apply { moveTo(x, y) }
        val secondTap = Path().apply { moveTo(x, y) }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(firstTap, 0, 55))
            .addStroke(GestureDescription.StrokeDescription(secondTap, 150, 55))
            .build()

        return dispatchGesture(gesture, null, null)
    }

    private data class LikeMatch(
        val node: AccessibilityNodeInfo,
        val alreadyLiked: Boolean
    )

    private fun findLikeNode(node: AccessibilityNodeInfo): LikeMatch? {
        val label = normalize(
            listOfNotNull(
                node.contentDescription?.toString(),
                node.text?.toString()
            ).joinToString(" ")
        )

        val alreadyLiked = containsAny(label, listOf(
            "unlike",
            "liked",
            "remove like",
            "تم الاعجاب",
            "الغاء الاعجاب",
            "ازاله الاعجاب"
        ))

        val looksLikeLikeButton = containsAny(label, listOf(
            "like",
            "heart",
            "اعجاب",
            "اعجبني",
            "قلب"
        ))

        if (looksLikeLikeButton) {
            val clickable = findClickableAncestor(node)
            return LikeMatch(clickable ?: node, alreadyLiked)
        }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val result = findLikeNode(child)
            if (result != null) return result
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            depth++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun normalize(value: String): String {
        return value.lowercase()
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .trim()
    }

    private fun containsAny(value: String, options: List<String>): Boolean {
        return options.any { value.contains(it) }
    }
}
