package com.voiceflow.ai.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class TextInsertionService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    companion object {
        @Volatile private var active: TextInsertionService? = null
        fun insert(text: String): Boolean {
            val service = active ?: return false
            val root = service.rootInActiveWindow ?: return false
            val target = findFocusedEditable(root) ?: return false
            val args = android.os.Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
            return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
        private fun findFocusedEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (node.isFocused && node.isEditable && node.isEnabled) return node
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = findFocusedEditable(child)
                if (found != null) return found
            }
            return null
        }
    }
    override fun onServiceConnected() { super.onServiceConnected(); active = this }
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }
}