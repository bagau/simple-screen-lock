package com.example.screenlock

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class ScreenLockAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        ScreenLockManager.disableService(applicationContext)
        disableSelf()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
