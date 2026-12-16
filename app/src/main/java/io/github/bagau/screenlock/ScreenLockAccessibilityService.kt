package io.github.bagau.screenlock

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ScreenLockAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        ScreenLockManager.onServiceConnected(this)
        if (ScreenLockManager.consumeLockRequest()) {
            performLock()
        }
        ScreenLockManager.onServiceDisabled(applicationContext, this)
        disableSelf()
    }

    fun lockAndDisable() {
        ScreenLockManager.cancelCleanup()
        performLock()
        ScreenLockManager.onServiceDisabled(applicationContext, this)
        disableSelf()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        ScreenLockManager.onServiceUnbound(applicationContext, this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        ScreenLockManager.onServiceUnbound(applicationContext, this)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    private fun performLock() {
        if (!performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) &&
            !ScreenLockManager.isDeviceLocked(applicationContext)
        ) {
            Toast.makeText(applicationContext, "Could not lock screen", Toast.LENGTH_SHORT).show()
        }
    }
}
