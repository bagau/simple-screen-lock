package io.github.bagau.screenlock

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class ScreenLockAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        ScreenLockManager.onServiceConnected(this)
        if (ScreenLockManager.consumeLockRequest()) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
        disableSelf()
    }

    fun lockAndDisable() {
        ScreenLockManager.cancelFallback()
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        disableSelf()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        ScreenLockManager.onServiceDisconnected(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        ScreenLockManager.onServiceDisconnected(this)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
