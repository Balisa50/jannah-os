package com.jannahos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahSpacing
import com.jannahos.ui.theme.JannahType

/** Legacy entry point; renders the SIRAJ kit title so every older screen matches. */
@Composable
fun ScreenHeader(
    title: String,
    eyebrow: String,
    subtitle: String? = null,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(JannahColors.Cream).statusBarsPadding()) {
        com.jannahos.ui.kit.PageTitle(title = title, eyebrow = eyebrow, subtitle = subtitle, onBack = onBack)
    }
}

/** Legacy entry point; renders the SIRAJ kit title. */
@Composable
fun ScreenTitle(
    title: String,
    eyebrow: String,
    subtitle: String? = null
) {
    Column(Modifier.fillMaxWidth().background(JannahColors.Cream).statusBarsPadding()) {
        com.jannahos.ui.kit.PageTitle(title = title, eyebrow = eyebrow, subtitle = subtitle)
    }
}
