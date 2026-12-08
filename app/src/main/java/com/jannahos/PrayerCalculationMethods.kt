package com.jannahos

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.HighLatitudeRule

/**
 * Official prayer-time methods, one per authority.
 *
 * Angles and per-prayer minute offsets follow each authority's published practice.
 * References (checked 2026-12):
 *  - api.aladhan.com/v1/methods for angles, and Aladhan's applied offsets for
 *    Diyanet (Turkey), Morocco, Dubai and Portugal.
 *  - JAKIM (Malaysia): Fajr 18° since Ramadan 2020 (not the older 20°), with
 *    ihtiyati offsets reproducing the official e-Solat table for Kuala Lumpur.
 *  - Kemenag (Indonesia): Fajr 20°, reaffirmed December 2025.
 *
 * Golden tests (PrayerAccuracyTest) compare these against reference timetables
 * for cities across every region, so a wrong angle fails the build.
 */
object PrayerCalculationMethods {

    data class Offsets(
        val fajr: Int = 0, val sunrise: Int = 0, val dhuhr: Int = 0,
        val asr: Int = 0, val maghrib: Int = 0, val isha: Int = 0
    )

    data class Spec(
        val id: String,
        val label: String,
        val authority: String,
        val base: CalculationMethod?,
        val fajrAngle: Double = 0.0,
        val ishaAngle: Double = 0.0,
        /** Minutes after Maghrib, for methods that fix Isha by time rather than angle. */
        val ishaInterval: Int = 0,
        val offsets: Offsets = Offsets()
    )

    val all: List<Spec> = listOf(
        Spec("MWL", "Muslim World League", "Muslim World League", null, 18.0, 17.0),
        Spec("UMM_AL_QURA", "Umm al-Qura", "Umm al-Qura University, Makkah", null, 18.5, ishaInterval = 90),
        Spec("EGYPT", "Egyptian General Authority", "Egyptian General Authority of Survey", null, 19.5, 17.5),
        Spec("KARACHI", "Karachi", "University of Islamic Sciences, Karachi", null, 18.0, 18.0),
        Spec("NORTH_AMERICA", "ISNA / North America", "Islamic Society of North America", null, 15.0, 15.0),
        Spec("TURKEY", "Diyanet (Turkey)", "Diyanet İşleri Başkanlığı", null, 18.0, 17.0,
            offsets = Offsets(sunrise = -7, dhuhr = 5, asr = 4, maghrib = 7)),
        Spec("JAKIM", "JAKIM (Malaysia)", "Jabatan Kemajuan Islam Malaysia", null, 18.0, 18.0,
            offsets = Offsets(fajr = 2, sunrise = -1, dhuhr = 3, asr = 2, maghrib = 1, isha = 2)),
        Spec("KEMENAG", "Kemenag (Indonesia)", "Kementerian Agama Republik Indonesia", null, 20.0, 18.0),
        Spec("SINGAPORE", "MUIS (Singapore)", "Majlis Ugama Islam Singapura", null, 20.0, 18.0),
        Spec("DUBAI", "Dubai (UAE)", "UAE (Dubai)", null, 18.2, 18.2, offsets = Offsets(dhuhr = 3, maghrib = 3)),
        Spec("GULF", "Gulf region", "Gulf region", null, 19.5, ishaInterval = 90),
        Spec("KUWAIT", "Kuwait", "Kuwait", null, 18.0, 17.5),
        Spec("QATAR", "Qatar", "Qatar", null, 18.0, ishaInterval = 90),
        Spec("MOROCCO", "Morocco", "Ministry of Habous, Morocco", null, 19.0, 17.0,
            offsets = Offsets(dhuhr = 5, maghrib = 5)),
        Spec("ALGERIA", "Algeria", "Algeria", null, 18.0, 17.0),
        Spec("TUNISIA", "Tunisia", "Tunisia", null, 18.0, 18.0),
        Spec("JORDAN", "Jordan", "Ministry of Awqaf, Jordan", null, 18.0, 18.0, offsets = Offsets(maghrib = 5)),
        Spec("RUSSIA", "Russia", "Spiritual Administration of Muslims of Russia", null, 16.0, 15.0),
        // Isha is 77 min after Maghrib, and Maghrib is sunset + 3; the library counts from sunset.
        Spec("PORTUGAL", "Portugal", "Comunidade Islâmica de Lisboa", null, 18.0, ishaInterval = 80,
            offsets = Offsets(dhuhr = 5, maghrib = 3)),
        Spec("FRANCE", "UOIF (France)", "Union des Organisations Islamiques de France", null, 12.0, 12.0),
        Spec("MOONSIGHTING", "Moonsighting Committee", "Moonsighting Committee Worldwide", CalculationMethod.MOON_SIGHTING_COMMITTEE),
    )

    private val byId = all.associateBy { it.id }

    private fun normalize(value: String?): String =
        value?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_').orEmpty()

    /** Resolves stored preferences, including legacy names; unknown -> MWL. */
    fun spec(value: String?): Spec = when (val v = normalize(value)) {
        "MUSLIM_WORLD_LEAGUE" -> byId.getValue("MWL")
        "EGYPTIAN" -> byId.getValue("EGYPT")
        "UNIVERSITY_OF_ISLAMIC_SCIENCES_KARACHI" -> byId.getValue("KARACHI")
        "MAKKAH", "UMM_AL_QURA" -> byId.getValue("UMM_AL_QURA")
        "ISNA" -> byId.getValue("NORTH_AMERICA")
        "DIYANET" -> byId.getValue("TURKEY")
        else -> byId[v] ?: byId.getValue("MWL")
    }

    fun label(value: String?): String = spec(value).label

    /**
     * Full calculation parameters for a stored preference at a latitude.
     * Above 48° the twilight-angle rule keeps Fajr and Isha sensible in summer.
     */
    fun parameters(value: String?, latitude: Double = 0.0): CalculationParameters {
        val s = spec(value)
        val p = (s.base ?: CalculationMethod.OTHER).parameters
        if (s.base == null) {
            p.fajrAngle = s.fajrAngle
            p.ishaAngle = s.ishaAngle
            p.ishaInterval = s.ishaInterval
            p.methodAdjustments.fajr = s.offsets.fajr
            p.methodAdjustments.sunrise = s.offsets.sunrise
            p.methodAdjustments.dhuhr = s.offsets.dhuhr
            p.methodAdjustments.asr = s.offsets.asr
            p.methodAdjustments.maghrib = s.offsets.maghrib
            p.methodAdjustments.isha = s.offsets.isha
        }
        if (kotlin.math.abs(latitude) >= 48.0) p.highLatitudeRule = HighLatitudeRule.TWILIGHT_ANGLE
        return p
    }

    /** Legacy accessor kept for older call sites and tests. */
    fun fromPreference(value: String?): CalculationMethod {
        return when (normalize(value)) {
            "MWL", "MUSLIM_WORLD_LEAGUE" -> CalculationMethod.MUSLIM_WORLD_LEAGUE
            "EGYPT", "EGYPTIAN" -> CalculationMethod.EGYPTIAN
            "KARACHI", "UNIVERSITY_OF_ISLAMIC_SCIENCES_KARACHI" -> CalculationMethod.KARACHI
            "UMM_AL_QURA", "MAKKAH" -> CalculationMethod.UMM_AL_QURA
            "DUBAI" -> CalculationMethod.DUBAI
            "NORTH_AMERICA", "ISNA" -> CalculationMethod.NORTH_AMERICA
            "KUWAIT" -> CalculationMethod.KUWAIT
            "QATAR" -> CalculationMethod.QATAR
            "SINGAPORE", "JAKIM" -> CalculationMethod.SINGAPORE
            "OTHER" -> CalculationMethod.OTHER
            else -> CalculationMethod.MUSLIM_WORLD_LEAGUE
        }
    }
}
