package com.jannahos.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jannahos.tr
import com.jannahos.ui.pressClickable
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

/** The building blocks every screen is made of, so they all look and behave the same. */
object Kit {
    val Gutter = 20.dp
    val Card = RoundedCornerShape(20.dp)
}

/** Title bar with a back arrow. */
@Composable
fun PageBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"), tint = JannahColors.Ink)
        }
        Spacer(Modifier.width(4.dp))
        Text(title, style = JannahType.title, color = JannahColors.Ink, maxLines = 1)
    }
}

/** A page with a fixed title bar and scrolling content. */
@Composable
fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        PageBar(title, onBack)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Kit.Gutter)) {
            content()
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** A card of related rows, with a short label above when it helps. */
@Composable
fun Group(label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (label != null) {
        Text(label, style = JannahType.caption, color = JannahColors.Muted, modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp))
    } else Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().clip(Kit.Card).background(JannahColors.Card), content = content)
}

@Composable
private fun RowBody(title: String, modifier: Modifier, icon: ImageVector? = null, iconTint: Color = JannahColors.Orange, titleColor: Color = JannahColors.Ink, end: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 58.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
        }
        Text(title, style = JannahType.body, color = titleColor, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        end()
    }
}

/** A row that opens something. [value] shows the current choice. */
@Composable
fun LinkRow(title: String, value: String? = null, icon: ImageVector? = null, valueColor: Color = JannahColors.Muted, chevron: Boolean = true, onClick: () -> Unit) {
    RowBody(title, Modifier.clickable(role = Role.Button, onClick = onClick), icon) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value != null) Text(value, style = JannahType.bodySmall, color = valueColor, textAlign = TextAlign.End, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                // A long value (a ringtone's name) never squeezes the title out of its row.
                modifier = Modifier.padding(end = if (chevron) 4.dp else 0.dp).widthIn(max = 160.dp))
            if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = JannahColors.Faint, modifier = Modifier.size(22.dp))
        }
    }
}

/** A row with a switch; the whole row toggles it. */
@Composable
fun SwitchRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    RowBody(title, Modifier.toggleable(value = on, role = Role.Switch, onValueChange = onChange)) {
        Switch(checked = on, onCheckedChange = null, colors = SwitchDefaults.colors(
            checkedTrackColor = JannahColors.Orange, checkedThumbColor = JannahColors.OnOrange,
            uncheckedTrackColor = JannahColors.SurfaceAlt, uncheckedThumbColor = JannahColors.Muted, uncheckedBorderColor = JannahColors.Border))
    }
}

/** One of several choices; the chosen one carries a tick. */
@Composable
fun PickRow(title: String, chosen: Boolean, onClick: () -> Unit) {
    RowBody(title, Modifier.selectable(selected = chosen, role = Role.RadioButton, onClick = onClick),
        titleColor = if (chosen) JannahColors.Orange else JannahColors.Ink) {
        // Always takes its space, so choosing doesn't shift the row.
        Box(Modifier.size(22.dp)) {
            if (chosen) Icon(Icons.Default.Check, contentDescription = null, tint = JannahColors.Orange)
        }
    }
}

@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp))
            .background(if (enabled) JannahColors.Orange else JannahColors.Card)
            .pressClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = JannahType.button, color = if (enabled) JannahColors.OnOrange else JannahColors.Faint)
    }
}

/** A small round badge, e.g. the number of things to fix. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier) = Box(modifier.size(8.dp).clip(CircleShape).background(color))

/** Pick one of a few values. */
@Composable
fun <T> PickDialog(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JannahColors.Card,
        title = { Text(title, style = JannahType.title, color = JannahColors.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (v, label) -> PickRow(label, v == selected) { onPick(v); onDismiss() } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close"), color = JannahColors.Muted) } }
    )
}
