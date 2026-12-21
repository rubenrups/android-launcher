package com.rubenrups.launcher.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast

private const val NAV_MAPS_PACKAGE = "com.google.android.apps.maps"

/** True when the runtime permission is granted. */
fun Context.hasPermission(permission: String): Boolean =
    checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/**
 * Starts [intent] as a new task. If nothing can handle it (or the start fails) the user gets a short toast
 * instead of a tap that silently does nothing. Returns whether the start succeeded.
 */
fun Context.safeStart(intent: Intent, failureMessage: String = "Couldn't open that: no app can handle it"): Boolean {
    val ok = runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok) Toast.makeText(this, failureMessage, Toast.LENGTH_SHORT).show()
    return ok
}

/** Opens a navigation link in Google Maps, else in any app that understands it; tells the user when none does. */
fun openNavigation(context: Context, uri: Uri): Boolean {
    val viaMaps = Intent(Intent.ACTION_VIEW, uri).setPackage(NAV_MAPS_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(viaMaps) }.isSuccess) return true
    return context.safeStart(Intent(Intent.ACTION_VIEW, uri), "No navigation app found")
}
