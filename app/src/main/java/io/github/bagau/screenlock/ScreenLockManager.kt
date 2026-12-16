package io.github.bagau.screenlock

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import java.lang.ref.WeakReference

object ScreenLockManager {
    private const val FALLBACK_TIMEOUT_MS = 1500L
    private const val LOCK_REQUEST_TTL_MS = 3000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var fallbackRunnable: Runnable? = null

    @Volatile
    private var lockRequestTimeMs = 0L

    @Volatile
    private var activeService: WeakReference<ScreenLockAccessibilityService>? = null

    fun lockScreen(context: Context) {
        val appContext = context.applicationContext
        if (!hasWriteSecureSettings(appContext)) {
            val command = "adb shell pm grant ${appContext.packageName} android.permission.WRITE_SECURE_SETTINGS"
            Toast.makeText(appContext, "Run via ADB:\n$command", Toast.LENGTH_LONG).show()
            return
        }

        activeService?.get()?.let { service ->
            service.lockAndDisable()
            return
        }

        lockRequestTimeMs = SystemClock.elapsedRealtime()
        enableService(appContext)
        scheduleFallbackDisable(appContext)
    }

    fun onServiceConnected(service: ScreenLockAccessibilityService) {
        activeService = WeakReference(service)
        cancelFallback()
    }

    fun onServiceDisconnected(service: ScreenLockAccessibilityService) {
        if (activeService?.get() === service) {
            activeService = null
        }
    }

    fun consumeLockRequest(): Boolean {
        val requestedAt = lockRequestTimeMs
        lockRequestTimeMs = 0L
        return requestedAt != 0L && (SystemClock.elapsedRealtime() - requestedAt) <= LOCK_REQUEST_TTL_MS
    }

    fun cancelFallback() {
        fallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        fallbackRunnable = null
    }

    private fun disableService(context: Context) {
        val appContext = context.applicationContext
        cancelFallback()
        if (!hasWriteSecureSettings(appContext)) return

        val component = ComponentName(appContext, ScreenLockAccessibilityService::class.java)
        val targets = setOf(component.flattenToString(), component.flattenToShortString())

        val current = getEnabledServices(appContext)
        val updated = current.filterNot { it in targets }
        if (updated.size == current.size) return

        try {
            Settings.Secure.putString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                updated.joinToString(":")
            )
            if (updated.isEmpty()) {
                Settings.Secure.putInt(
                    appContext.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                )
            }
        } catch (_: SecurityException) {
        }
    }

    private fun enableService(context: Context) {
        val component = ComponentName(context, ScreenLockAccessibilityService::class.java)
        val serviceName = component.flattenToString()
        val targets = setOf(serviceName, component.flattenToShortString())

        val current = getEnabledServices(context)
        val updated = if (current.any { it in targets }) current else current + serviceName

        try {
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
        } catch (_: SecurityException) {
        }
    }

    private fun scheduleFallbackDisable(context: Context) {
        cancelFallback()
        val runnable = Runnable { disableService(context) }
        fallbackRunnable = runnable
        mainHandler.postDelayed(runnable, FALLBACK_TIMEOUT_MS)
    }

    private fun hasWriteSecureSettings(context: Context): Boolean {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun getEnabledServices(context: Context): List<String> {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        return raw?.split(':')?.filter { it.isNotBlank() } ?: emptyList()
    }
}
