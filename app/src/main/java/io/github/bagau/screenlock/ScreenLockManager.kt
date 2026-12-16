package io.github.bagau.screenlock

import android.Manifest
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import java.lang.ref.WeakReference

object ScreenLockManager {
    private const val FALLBACK_TIMEOUT_MS = 1500L
    private const val LOCK_REQUEST_TTL_MS = 3000L
    private const val LOCK_COOLDOWN_MS = 1500L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var cleanupRunnable: Runnable? = null

    @Volatile
    private var lockRequestTimeMs = 0L

    @Volatile
    private var lastLockAttemptMs = 0L

    @Volatile
    private var activeService: WeakReference<ScreenLockAccessibilityService>? = null

    fun lockScreen(context: Context) {
        val appContext = context.applicationContext
        if (isScreenOff(appContext)) return

        if (!hasWriteSecureSettings(appContext)) {
            if (!isDeviceLocked(appContext)) {
                val command = "adb shell pm grant ${appContext.packageName} android.permission.WRITE_SECURE_SETTINGS"
                Toast.makeText(appContext, "Run via ADB:\n$command", Toast.LENGTH_LONG).show()
            }
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (lastLockAttemptMs != 0L && (now - lastLockAttemptMs) < LOCK_COOLDOWN_MS) return
        lastLockAttemptMs = now

        val service = activeService?.get()
        if (service != null) {
            activeService = null
            service.lockAndDisable()
            return
        }

        lockRequestTimeMs = now
        if (enableService(appContext)) {
            scheduleCleanup(appContext, FALLBACK_TIMEOUT_MS)
        } else {
            lockRequestTimeMs = 0L
        }
    }

    fun onServiceConnected(service: ScreenLockAccessibilityService) {
        activeService = WeakReference(service)
        cancelCleanup()
    }

    fun clearActiveService(service: ScreenLockAccessibilityService) {
        if (activeService?.get() === service) {
            activeService = null
        }
    }

    fun onServiceDisabled(context: Context, service: ScreenLockAccessibilityService) {
        clearActiveService(service)
        scheduleCleanup(context.applicationContext, FALLBACK_TIMEOUT_MS)
    }

    fun onServiceUnbound(context: Context, service: ScreenLockAccessibilityService) {
        clearActiveService(service)
        cleanupService(context.applicationContext)
    }

    fun consumeLockRequest(): Boolean {
        val requestedAt = lockRequestTimeMs
        lockRequestTimeMs = 0L
        return requestedAt != 0L && (SystemClock.elapsedRealtime() - requestedAt) <= LOCK_REQUEST_TTL_MS
    }

    fun cancelCleanup() {
        cleanupRunnable?.let { mainHandler.removeCallbacks(it) }
        cleanupRunnable = null
    }

    private fun isScreenOff(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java)
        return powerManager?.isInteractive == false
    }

    fun isDeviceLocked(context: Context): Boolean {
        val keyguardManager = context.getSystemService(KeyguardManager::class.java)
        return keyguardManager?.isDeviceLocked == true
    }

    private fun cleanupService(context: Context) {
        val appContext = context.applicationContext
        cancelCleanup()
        if (!hasWriteSecureSettings(appContext)) return

        val component = ComponentName(appContext, ScreenLockAccessibilityService::class.java)
        val targets = setOf(component.flattenToString(), component.flattenToShortString())

        val current = getEnabledServices(appContext)
        val updated = current.filterNot { it in targets }

        try {
            if (updated.size != current.size) {
                Settings.Secure.putString(
                    appContext.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    updated.joinToString(":")
                )
            }
            if (updated.isEmpty()) {
                val enabled = Settings.Secure.getInt(
                    appContext.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                )
                if (enabled != 0) {
                    Settings.Secure.putInt(
                        appContext.contentResolver,
                        Settings.Secure.ACCESSIBILITY_ENABLED,
                        0
                    )
                }
            }
        } catch (_: SecurityException) {
        }
    }

    private fun enableService(context: Context): Boolean {
        val component = ComponentName(context, ScreenLockAccessibilityService::class.java)
        val serviceName = component.flattenToString()
        val targets = setOf(serviceName, component.flattenToShortString())

        val current = getEnabledServices(context)
        val withoutSelf = current.filterNot { it in targets }

        return try {
            if (withoutSelf.size != current.size) {
                Settings.Secure.putString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    withoutSelf.joinToString(":")
                )
            }
            Settings.Secure.putString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                (withoutSelf + serviceName).joinToString(":")
            )
            Settings.Secure.putInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                1
            )
            true
        } catch (_: SecurityException) {
            if (!isDeviceLocked(context)) {
                Toast.makeText(
                    context,
                    "Permission error: re-grant WRITE_SECURE_SETTINGS via ADB",
                    Toast.LENGTH_LONG
                ).show()
            }
            false
        }
    }

    private fun scheduleCleanup(context: Context, delayMs: Long) {
        cancelCleanup()
        val runnable = Runnable { cleanupService(context) }
        cleanupRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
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
