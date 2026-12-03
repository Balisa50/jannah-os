package com.jannahos.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

/**
 * The SIRAJ design kit: one set of building blocks for every screen.
 * Editorial and calm: serif titles, small ember eyebrows, thin dividers,
 * soft cards only where something is actionable.
 */
object Kit {
    val Gutter = 24.dp
    val CardShape = RoundedCornerShape(20.dp)
    val PillShape = RoundedCornerShape(50)
}

@Composable
fun PageTitle(title: String, eyebrow: String? = null, subtitle: String? = null, onBack: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Kit.Gutter).padding(top = if (onBack != null) 8.dp else 28.dp, bottom = 12.dp)) {
        if (onBack != null) {
            Text("←", style = JannahType.title, color = JannahColors.Ink,
                modifier = Modifier.clip(Kit.PillShape).clickable(onClick = onBack).padding(end = 12.dp, top = 8.dp, bottom = 8.dp))
            Spacer(Modifier.height(8.dp))
        }
        if (eyebrow != null) {
            Text(eyebrow.uppercase(), style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
            Spacer(Modifier.height(6.dp))
        }
        Text(title, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 36.sp, lineHeight = 42.sp, color = JannahColors.Ink)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = JannahType.bodySmall, color = JannahColors.Muted)
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = JannahType.eyebrow, color = JannahColors.OrangeDeep,
        modifier = modifier.padding(horizontal = Kit.Gutter).padding(top = 28.dp, bottom = 4.dp))
}

/** A tappable row: title, optional detail underneath, optional value on the right. */
@Composable
fun NavRow(
    title: String,
    detail: String? = null,
    value: String? = null,
    valueColor: Color = JannahColors.Muted,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Kit.Gutter, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
                if (detail != null) Text(detail, style = JannahType.caption, color = JannahColors.Muted)
            }
            if (value != null) {
                Text(value, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = valueColor,
                    modifier = Modifier.padding(start = 12.dp))
            }
            Text("›", fontSize = 22.sp, color = JannahColors.Faint, modifier = Modifier.padding(start = 10.dp))
        }
        if (showDivider) HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = Kit.Gutter))
    }
}

@Composable
fun Pill(label: String, filled: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label,
        modifier = modifier.clip(Kit.PillShape)
            .background(if (filled) JannahColors.Ink else Color.Transparent)
            .border(1.dp, if (filled) JannahColors.Ink else JannahColors.Border, Kit.PillShape)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        style = JannahType.button, color = if (filled) JannahColors.Cream else JannahColors.Ink, textAlign = TextAlign.Center
    )
}

@Composable
fun SurfaceCard(modifier: Modifier = Modifier, dark: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(Kit.CardShape)
            .background(if (dark) JannahColors.Ink else JannahColors.Surface)
            .then(if (dark) Modifier else Modifier.border(1.dp, JannahColors.Border, Kit.CardShape))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(22.dp),
        content = content
    )
}
