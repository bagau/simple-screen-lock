package io.github.bagau.screenlock

import android.app.Activity
import android.os.Bundle

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScreenLockManager.lockScreen(this)
        finish()
    }
}
