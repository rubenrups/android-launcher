package com.rubenrups.launcher.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** What we can say about a runtime permission when the user taps an "allow" affordance. */
enum class PermissionState {
    Granted,

    /** The system dialog will still show, so launching the request does something. */
    Askable,

    /** Denied with "don't ask again" (or twice on Android 11+): the system dialog is a silent no-op. */
    PermanentlyDenied,
}

/**
 * Pure rule. Android has no direct "permanently denied" query: once we have asked at least once and the system
 * says no rationale should be shown, the dialog will not appear again.
 */
object PermissionRules {
    fun resolve(granted: Boolean, askedBefore: Boolean, shouldShowRationale: Boolean): PermissionState = when {
        granted -> PermissionState.Granted
        askedBefore && !shouldShowRationale -> PermissionState.PermanentlyDenied
        else -> PermissionState.Askable
    }
}

private const val PREFS = "permission_ask"

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Opens this app's page in system settings, where a permanently denied permission can be switched on. */
fun openAppPermissionSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

/**
 * A runtime-permission ask that does not go silent after a permanent denial: [launch] shows the system dialog
 * while it can, and otherwise opens the app's system settings page. Use [isPermanentlyDenied] to label the affordance.
 */
class PermissionAsk internal constructor(
    private val context: Context,
    private val request: (String) -> Unit,
) {
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun state(permission: String): PermissionState {
        val granted = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        val rationale = context.findActivity()?.shouldShowRequestPermissionRationale(permission) ?: false
        return PermissionRules.resolve(granted, prefs.getBoolean(permission, false), rationale)
    }

    fun isPermanentlyDenied(permission: String): Boolean = state(permission) == PermissionState.PermanentlyDenied

    fun launch(permission: String) {
        if (isPermanentlyDenied(permission)) {
            openAppPermissionSettings(context)
        } else {
            prefs.edit().putBoolean(permission, true).apply()
            request(permission)
        }
    }
}

/** Drop-in for `rememberLauncherForActivityResult(RequestPermission())` with the permanent-denial escape hatch. */
@Composable
fun rememberPermissionAsk(onResult: (Boolean) -> Unit): PermissionAsk {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onResult)
    return remember(context, launcher) { PermissionAsk(context) { launcher.launch(it) } }
}
