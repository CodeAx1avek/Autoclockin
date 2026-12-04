package com.example.autoclockin

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ClockInAccessibilityService : AccessibilityService() {

    private val TAG = "ClockInAccessibility"
    private val prefs = Prefs.getInstance(this)

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Check if we're awaiting a Keka click
        if (!prefs.awaitingKekaClick) return

        // Check if the event is from Keka app
        val packageName = event.packageName?.toString()
        if (packageName != "com.keka.attendance") return

        // Only process window state changed or content changed events
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CHANGED) {

            performClockInClick()
        }
    }

    private fun performClockInClick() {
        val root = rootInActiveWindow ?: return

        // Strategy 1: Find by text "Clock In" or "Check In"
        var nodes = root.findAccessibilityNodeInfosByText("Clock In")
        if (nodes.isEmpty()) {
            nodes = root.findAccessibilityNodeInfosByText("Check In")
        }
        if (nodes.isEmpty()) {
            nodes = root.findAccessibilityNodeInfosByText("Clock In")
        }

        // Filter clickable nodes
        val clickableNodes = nodes.filter { it.isClickable }
        if (clickableNodes.isNotEmpty()) {
            val clicked = clickableNodes.first().performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (clicked) {
                Log.i(TAG, "Clicked clock-in button via text match")
                LogManager.addLog(prefs, "Accessibility click performed (text match)", LogType.SUCCESS)
                prefs.awaitingKekaClick = false
                return
            }
        }

        // Strategy 2: Find by common resource IDs
        val resourceIds = listOf(
            "clock_in_button",
            "btn_clock_in",
            "btnCheckIn",
            "button_clock_in",
            "tv_clock_in",
            "check_in_button",
            "btn_clockin"
        )

        for (id in resourceIds) {
            val idNodes = root.findAccessibilityNodeInfosByViewId(id)
            val clickableIdNodes = idNodes.filter { it.isClickable }
            if (clickableIdNodes.isNotEmpty()) {
                val clicked = clickableIdNodes.first().performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) {
                    Log.i(TAG, "Clicked clock-in button via ID: $id")
                    LogManager.addLog(prefs, "Accessibility click performed (ID: $id)", LogType.SUCCESS)
                    prefs.awaitingKekaClick = false
                    return
                }
            }
        }

        // Strategy 3: Find all clickable buttons and check their text/description
        val allClickables = mutableListOf<AccessibilityNodeInfo>()
        findClickableNodes(root, allClickables)

        for (node in allClickables) {
            val text = node.text?.toString().toLowerCase() ?: ""
            val desc = node.contentDescription?.toString().toLowerCase() ?: ""
            val combined = "$text $desc"

            if (combined.contains("clock") && combined.contains("in") ||
                combined.contains("check") && combined.contains("in") ||
                combined.contains("sign") && combined.contains("in") ||
                combined.contains("attendance") && combined.contains("mark")) {

                val clicked = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) {
                    Log.i(TAG, "Clicked clock-in button via heuristic: $combined")
                    LogManager.addLog(prefs, "Accessibility click performed (heuristic)", LogType.SUCCESS)
                    prefs.awaitingKekaClick = false
                    return
                }
            }
        }

        Log.w(TAG, "Could not find clock-in button in Keka")
        LogManager.addLog(prefs, "Could not find clock-in button", LogType.WARNING)
    }

    private fun findClickableNodes(node: AccessibilityNodeInfo, result: MutableList<AccessibilityNodeInfo>) {
        if (node.isClickable) {
            result.add(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                findClickableNodes(child, result)
            }
        }
    }

    override fun onInterrupt() {
        Log.i(TAG, "Accessibility service interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "Accessibility service connected")
        LogManager.addLog(prefs, "Accessibility service connected", LogType.INFO)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "Accessibility service destroyed")
    }
}