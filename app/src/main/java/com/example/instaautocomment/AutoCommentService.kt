package com.example.instaautocomment

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityEvent

class AutoCommentService : AccessibilityService() {
    private val targetText = "Impossible 🗿🔥"
    private var hasCommented = false

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val rootNode: AccessibilityNodeInfo = rootInActiveWindow ?: return
        if (!hasCommented) {
            if (searchAndComment(rootNode)) {
                hasCommented = true
            }
        }
    }

    private fun searchAndComment(node: AccessibilityNodeInfo): Boolean {
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (child.className?.toString()?.contains("EditText") == true) {
                val arguments = Bundle()
                arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHAR_SEQUENCE, targetText)
                child.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
                clickPostButton(node)
                return true
            }
            if (searchAndComment(child)) return true
        }
        return false
    }

    private fun clickPostButton(rootNode: AccessibilityNodeInfo) {
        val nodes = rootNode.findAccessibilityNodeInfosByText("نشر")
        for (node in nodes) {
            if (node.isClickable) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                break
            }
        }
    }

    override fun onInterrupt() {}
}
