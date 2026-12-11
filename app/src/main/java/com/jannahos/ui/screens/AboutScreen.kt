package com.jannahos.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.kit.Kit
import com.jannahos.ui.kit.NavRow
import com.jannahos.ui.kit.PageTitle
import com.jannahos.ui.kit.SectionLabel
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    fun open(url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    Column(Modifier.fillMaxSize().background(JannahColors.Cream).verticalScroll(rememberScrollState())) {
        PageTitle(title = "About SIRAJ", eyebrow = "سِرَاج · a lamp", onBack = onBack)

        Paragraph(
            "SIRAJ arranges your phone around salah. It shows prayer on your lock screen, holds notifications while you pray, " +
                "and puts the Quran and hadith one shortcut away wherever you write."
        )

        SectionLabel("Principles")
        Paragraph(
            "No feed, no streaks, no scores, no ads. SIRAJ never measures your religion. " +
                "Quran, hadith, prayer times and the layer are free and work offline."
        )

        SectionLabel("Privacy")
        Paragraph(
            "No account. Your notes, settings and history stay on this phone, encrypted where they are stored. " +
                "Prayer times are calculated on the device. Salah Shield never reads what your notifications " +
                "say. Voice input uses your phone's speech service. If you connect an AI provider, only the text you send " +
                "to it leaves the phone."
        )

        SectionLabel("Sources")
        NavRow("Quran text: Tanzil Project", "Uthmani text v1.1 · Creative Commons Attribution 3.0 · tanzil.net") { open("https://tanzil.net") }
        NavRow("Mushaf pages", "Madani page layout from Tanzil Quran Metadata 1.0 \u00B7 Creative Commons Attribution 3.0") { open("https://tanzil.net/docs/quran_metadata") }
        NavRow("Hadith collections (Arabic)", "Sahih al-Bukhari, Sahih Muslim, Sunan Abi Dawud, Jami' at-Tirmidhi, Sunan an-Nasa'i, Sunan Ibn Majah, 40 Hadith an-Nawawi") { }
        NavRow("Hadith in English: HadeethEnc.com", "Encyclopedia of Translated Prophetic Hadiths · ${com.jannahos.siraj.knowledge.HadeethEnc.VERSION} · text unmodified, with their grades") { open("https://hadeethenc.com") }
        NavRow("English translation: Pickthall (1930)", "Muhammad Marmaduke Pickthall, public domain · via Tanzil") { open("https://tanzil.net/trans/") }
        NavRow("Recitation audio: Islamic Network", "Streamed verse by verse from cdn.islamic.network (alquran.cloud) · recitations remain the copyright of their reciters") { open("https://alquran.cloud/cdn") }
        NavRow("Quran font", "Amiri Quran (SIL Open Font License)", showDivider = false) { }
        Paragraph(
            "Hadith gradings are not shown yet. When in doubt about a ruling, ask a qualified scholar. " +
                "SIRAJ does not issue fatwas."
        )

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text,
        style = JannahType.body.copy(lineHeight = 25.sp),
        color = JannahColors.Body,
        modifier = Modifier.padding(horizontal = Kit.Gutter, vertical = 8.dp)
    )
}
