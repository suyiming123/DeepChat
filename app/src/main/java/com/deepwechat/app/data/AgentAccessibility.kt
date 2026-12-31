package com.deepwechat.app.data

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AgentAccessibility : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 只做被动记录，不做自动操作
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun dumpScreen(): String {
        val root = rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        var count = 0
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 40 || count > 500) return
            count++
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = if (text.isNotEmpty()) text else desc
            if (label.isNotEmpty()) {
                val cls = node.className?.toString()?.substringAfterLast('.').orEmpty()
                sb.append("  ".repeat(depth))
                sb.append('·').append(cls)
                if (node.isClickable) sb.append("[可点]")
                if (node.isEditable) sb.append("[输入框]")
                sb.append(' ').append(label.take(80)).append('\n')
            }
            for (i in 0 until node.childCount) walk(node.getChild(i), depth + 1)
        }
        walk(root, 0)
        return sb.toString().trim()
    }

    fun clickByText(target: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = find(root) { n ->
            val t = n.text?.toString().orEmpty()
            val d = n.contentDescription?.toString().orEmpty()
            t.contains(target, true) || d.contains(target, true)
        } ?: return false
        var n: AccessibilityNodeInfo? = node
        var i = 0
        while (n != null && i < 8) {
            if (n.isClickable) {
                if (n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            n = n.parent
            i++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun setInputText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = find(root) { it.isEditable } ?: return false
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return true
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun tap(x: Int, y: Int): Boolean {
        val path = Path()
        path.moveTo(x.toFloat(), y.toFloat())
        val stroke = GestureDescription.StrokeDescription(path, 0, 60)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun swipe(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val h = dm.heightPixels
        val path = Path()
        when (direction.lowercase()) {
            "up" -> {
                path.moveTo(cx, h * 0.72f)
                path.lineTo(cx, h * 0.28f)
            }
            else -> {
                path.moveTo(cx, h * 0.28f)
                path.lineTo(cx, h * 0.72f)
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 220)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun find(root: AccessibilityNodeInfo, predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 3000) {
            val n = queue.removeFirst()
            visited++
            if (predicate(n)) return n
            for (i in 0 until n.childCount) {
                n.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: AgentAccessibility? = null
            private set

        fun running(): Boolean = instance != null
    }
}
