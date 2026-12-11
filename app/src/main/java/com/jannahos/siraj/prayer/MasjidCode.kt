package com.jannahos.siraj.prayer

import android.content.Context

/**
 * A masjid's timetable settings as one short code (shown as a QR): iqamah per prayer,
 * Jumu'ah, minute adjustments and Asr madhab. An imam sets it once; everyone scans it.
 * Example: SIRAJ1|fajr=a:20|dhuhr=t:13:30|jumuah=t:13:15|adj_isha=2|hanafi=0
 */
object MasjidCode {
    private const val PREFIX = "SIRAJ1"
    private val KEYS = PrayerProfile.PRAYERS + PrayerProfile.JUMUAH

    data class Timetable(
        val iqamah: Map<String, IqamahRule>,
        val adjustments: Map<String, Int>,
        val hanafiAsr: Boolean?
    )

    /** Pure. */
    fun encode(t: Timetable): String = buildList {
        add(PREFIX)
        KEYS.forEach { k -> t.iqamah[k]?.let { add("$k=${it.encode()}") } }
        PrayerProfile.PRAYERS.forEach { k -> t.adjustments[k]?.takeIf { it != 0 }?.let { add("adj_$k=$it") } }
        t.hanafiAsr?.let { add("hanafi=${if (it) 1 else 0}") }
    }.joinToString("|")

    /** Pure: null if this isn't a SIRAJ masjid code. Unknown parts are ignored. */
    fun decode(code: String): Timetable? {
        val parts = code.trim().split('|')
        if (parts.firstOrNull() != PREFIX) return null
        val iqamah = HashMap<String, IqamahRule>()
        val adj = HashMap<String, Int>()
        var hanafi: Boolean? = null
        parts.drop(1).forEach { part ->
            val k = part.substringBefore('=', ""); val v = part.substringAfter('=', "")
            when {
                k in KEYS -> IqamahRule.decode(v)?.let { iqamah[k] = it }
                k.startsWith("adj_") && k.removePrefix("adj_") in PrayerProfile.PRAYERS ->
                    v.toIntOrNull()?.takeIf { it in -30..30 }?.let { adj[k.removePrefix("adj_")] = it }
                k == "hanafi" -> hanafi = v == "1"
            }
        }
        return if (iqamah.isEmpty() && adj.isEmpty() && hanafi == null) null else Timetable(iqamah, adj, hanafi)
    }

    fun current(c: Context): Timetable = Timetable(
        iqamah = KEYS.filter { PrayerProfile.hasIqamahRule(c, it) }.associateWith { PrayerProfile.iqamahRule(c, it) },
        adjustments = PrayerProfile.PRAYERS.associateWith { PrayerProfile.adjustment(c, it) },
        hanafiAsr = PrayerProfile.hanafiAsr(c)
    )

    fun apply(c: Context, t: Timetable) {
        t.iqamah.forEach { (k, r) -> PrayerProfile.setIqamahRule(c, k, r) }
        t.adjustments.forEach { (k, m) -> PrayerProfile.setAdjustment(c, k, m) }
        t.hanafiAsr?.let { PrayerProfile.setHanafiAsr(c, it) }
    }
}
