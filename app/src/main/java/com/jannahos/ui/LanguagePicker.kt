package com.jannahos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jannahos.Lang
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import com.jannahos.ui.theme.LocalLanguageSwitch

/** English / Arabic. The page stays where it is and fades into the new language. */
@Composable
fun LanguagePicker(modifier: Modifier = Modifier) {
    val switch = LocalLanguageSwitch.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lang.Language.values().forEach { l ->
            val on = l == Lang.current
            Text(l.label, style = JannahType.bodySmall, color = if (on) JannahColors.OnOrange else JannahColors.Ink,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) JannahColors.Orange else JannahColors.SurfaceAlt)
                    .selectable(selected = on, role = Role.RadioButton) { if (!on) switch(l) }
                    .padding(horizontal = 18.dp, vertical = 11.dp))
        }
    }
}
