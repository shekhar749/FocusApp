package com.example.focuslock

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class FocusService : AccessibilityService() {
    private var lastKick = 0L

    companion object {
        // Blocked for the whole session, so the lock can't be switched off,
        // the app uninstalled, or the clock changed.
        val HARD_BLOCKED = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.android.vending",
            "com.miui.securitycenter",
            "com.samsung.android.packageinstaller"
        )
    }

    private fun alwaysAllowed(): Set<String> {
        val home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        )?.activityInfo?.packageName
        val dialer = (getSystemService(TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
        return setOfNotNull(packageName, home, dialer, "com.android.systemui")
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!FocusStore.isLocked(this)) return
        val pkg = e.packageName?.toString() ?: return
        val hard = pkg in HARD_BLOCKED
        if (!hard) {
            if (pkg in FocusStore.allowed(this) || pkg in alwaysAllowed()) return
            if (pkg.contains("inputmethod") || pkg.contains("keyboard")) return // keyboards
        }

        val now = System.currentTimeMillis()
        if (now - lastKick < 700) return
        lastKick = now
        performGlobalAction(GLOBAL_ACTION_HOME)
        Toast.makeText(this, "Focus mode is on", Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() {}
}
