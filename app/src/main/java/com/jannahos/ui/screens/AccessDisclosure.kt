package com.jannahos.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

/**
 * Special Android access that Google Play requires a prominent, in-app
 * disclosure (with affirmative consent) for, shown before sending the user
 * to the system settings page.
 */
enum class SpecialAccess(
    val title: String,
    val uses: String,
    val doesNot: String,
    val settingsAction: String
) {
    NOTIFICATIONS(
        title = "SIRAJ uses notification access",
        uses = "Salah Shield uses notification access to hold non-urgent notifications during prayer and give them back " +
            "afterwards. To decide, SIRAJ looks at which app sent each notification and its category (for example a call or an alarm).",
        doesNot = "SIRAJ does not read, store or send what your notifications say. It keeps only a count per app until " +
            "the “While you prayed” summary is shown, then deletes it. Nothing leaves your phone.",
        settingsAction = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
    );

    fun open(context: Context) {
        runCatching { context.startActivity(Intent(settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

@Composable
fun AccessDisclosureDialog(access: SpecialAccess, onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(access.title, style = JannahType.title, color = JannahColors.Ink) },
        text = {
            Column {
                Text(access.uses, style = JannahType.bodySmall, color = JannahColors.Body)
                Spacer(Modifier.height(12.dp))
                Text(access.doesNot, style = JannahType.bodySmall, color = JannahColors.Body)
                Spacer(Modifier.height(12.dp))
                Text(
                    "You can turn this off at any time in Android Settings.",
                    style = JannahType.caption,
                    color = JannahColors.Muted
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree) { Text("Agree and continue", color = JannahColors.OrangeDeep) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now", color = JannahColors.Muted) }
        },
        containerColor = JannahColors.Surface
    )
}
