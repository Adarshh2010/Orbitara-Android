package com.orbitara.astrology.notifications

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class PermissionState {
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED,
    NOT_YET_REQUESTED
}

object NotificationPermissionManager {

    private const val PREFS_NAME = "orbitara_permission_prefs"
    private const val KEY_REQUESTED_BEFORE = "has_requested_post_notifications"
    private const val KEY_EXPLANATION_SHOWN = "has_shown_pre_permission_dialog"

    private fun getPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Checks if notifications are permitted on this device across all Android versions.
     */
    fun hasNotificationPermission(context: Context): Boolean {
        // Step 1: Check system-level notification switch for the entire app
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }

        // Step 2: On Android 13+ (API 33), check runtime POST_NOTIFICATIONS permission
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Evaluates permission state for UI display and flow control.
     */
    fun getPermissionState(context: Context, shouldShowRationale: Boolean = false): PermissionState {
        if (hasNotificationPermission(context)) {
            return PermissionState.GRANTED
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            // Older Android versions: notifications disabled in system settings
            return PermissionState.DENIED
        }

        val requestedBefore = getPrefs(context).getBoolean(KEY_REQUESTED_BEFORE, false)
        return when {
            !requestedBefore -> PermissionState.NOT_YET_REQUESTED
            shouldShowRationale -> PermissionState.DENIED
            else -> PermissionState.PERMANENTLY_DENIED
        }
    }

    fun markPermissionRequested(context: Context) {
        getPrefs(context).edit().putBoolean(KEY_REQUESTED_BEFORE, true).apply()
    }

    fun hasShownExplanation(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_EXPLANATION_SHOWN, false)

    fun markExplanationShown(context: Context) {
        getPrefs(context).edit().putBoolean(KEY_EXPLANATION_SHOWN, true).apply()
    }

    /**
     * Creates an Intent to navigate the user straight to this app's notification settings.
     */
    fun createNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
    }
}
