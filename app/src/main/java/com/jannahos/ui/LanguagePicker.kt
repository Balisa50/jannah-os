package com.jannahos.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jannahos.Lang
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

/** English / العربية. Choosing one saves it and redraws the screen in that language. */
@Composable
fun LanguagePicker(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lang.Language.values().forEach { l ->
            val on = l == Lang.current
            Text(l.label, style = JannahType.bodySmall, color = if (on) JannahColors.OnOrange else JannahColors.Ink,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) JannahColors.Orange else JannahColors.Card)
                    .clickable {
                        if (!on) {
                            Lang.set(ctx, l)
                            (ctx as? Activity)?.recreate()
                        }
                    }.padding(horizontal = 16.dp, vertical = 9.dp))
        }
    }
}
