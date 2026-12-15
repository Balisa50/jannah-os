package com.jannahos.ui.screens

import android.Manifest
import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.jannahos.HealthCheck
import com.jannahos.NotificationAccess

/**
 * Returns "fix this item": the city page, Android's notification prompt while it can still be
 * shown, the app-pausing explanation, or the exact system screen for that one setting.
 */
@Composable
internal fun rememberFixer(onCity: () -> Unit, onChanged: () -> Unit): (HealthCheck.Item) -> Unit {
    val ctx = LocalContext.current
    var prompted by rememberSaveable { mutableStateOf(false) }
    var explain by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChanged() }
    if (explain) BlockerDialog { explain = false }
    return { item ->
        val intent = item.fix
        when {
            intent == null -> onCity()
            intent.action == Settings.ACTION_APP_NOTIFICATION_SETTINGS && Build.VERSION.SDK_INT >= 33 && !NotificationAccess.canPost(ctx) &&
                (!prompted || (ctx as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true) -> {
                prompted = true
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            intent.action == Settings.ACTION_ACCESSIBILITY_SETTINGS -> explain = true
            else -> HealthCheck.launch(ctx, intent)
        }
    }
}
