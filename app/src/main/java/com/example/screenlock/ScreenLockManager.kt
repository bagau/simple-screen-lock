package com.example.screenlock

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast

object ScreenLockManager {
    private const val FALLBACK_TIMEOUT_MS = 1500L
    private val mainHandler = Handler(Looper.getMainLooper())
    private var fallbackRunnable: Runnable? = null

    fun lockScreen(context: Context) {
        val appContext = context.applicationContext
        if (appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            val command = "adb shell pm grant ${appContext.packageName} android.permission.WRITE_SECURE_SETTINGS"
            Toast.makeText(appContext, "Run via ADB:\n$command", Toast.LENGTH_LONG).show()
            return
        }

        enableService(appContext)
        scheduleFallbackDisable(appContext)
    }

    fun disableService(context: Context) {
        val appContext = context.applicationContext
        fallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        fallbackRunnable = null

        val component = ComponentName(appContext, ScreenLockAccessibilityService::class.java)
        val targets = setOf(component.flattenToString(), component.flattenToShortString())

        val current = getEnabledServices(appContext)
        val updated = current.filterNot { it in targets }
        if (updated.size == current.size) return

        Settings.Secure.putString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            updated.joinToString(":")
        )
        Settings.Secure.putInt(
            appContext.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            if (updated.isNotEmpty()) 1 else 0
        )
    }

    private fun enableService(context: Context) {
        val component = ComponentName(context, ScreenLockAccessibilityService::class.java)
        val serviceName = component.flattenToString()
        val targets = setOf(serviceName, component.flattenToShortString())

        val current = getEnabledServices(context)
        val updated = if (current.any { it in targets }) current else current + serviceName

        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            updated.joinToString(":")
        )
        Settings.Secure.putInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            1
        )
    }

    private fun scheduleFallbackDisable(context: Context) {
        fallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable { disableService(context) }
        fallbackRunnable = runnable
        mainHandler.postDelayed(runnable, FALLBACK_TIMEOUT_MS)
    }

    private fun getEnabledServices(context: Context): List<String> {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        return raw?.split(':')?.filter { it.isNotBlank() } ?: emptyList()
    }
}
