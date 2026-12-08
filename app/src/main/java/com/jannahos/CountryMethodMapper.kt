package com.jannahos

/**
 * Country -> official prayer-time method (an id from [PrayerCalculationMethods.all]).
 *
 * Exact matching only: the previous substring matching gave Senegal ("SENEGAL"
 * contains "EG") Egypt's method and would have given the United Kingdom
 * ("UNITED KINGDOM" contains "IN") Karachi's.
 * Countries without a national authority in the list use the Muslim World League,
 * which is the common default there; users can override it and nudge each prayer.
 */
object CountryMethodMapper {
    private val methodByCountry: Map<String, String> = buildMap {
        fun put(method: String, vararg keys: String) = keys.forEach { put(norm(it), method) }

        put("UMM_AL_QURA", "SA", "SAU", "Saudi Arabia", "KSA", "YE", "Yemen")
        put("DUBAI", "AE", "ARE", "UAE", "United Arab Emirates")
        put("KUWAIT", "KW", "Kuwait")
        put("QATAR", "QA", "Qatar")
        put("GULF", "BH", "Bahrain", "OM", "Oman")
        put("EGYPT", "EG", "Egypt", "SD", "Sudan", "LY", "Libya")
        put("TURKEY", "TR", "TUR", "Turkey", "Türkiye", "Turkiye")
        put("JAKIM", "MY", "Malaysia", "BN", "Brunei")
        put("KEMENAG", "ID", "Indonesia")
        put("SINGAPORE", "SG", "Singapore")
        put("MOROCCO", "MA", "Morocco")
        put("ALGERIA", "DZ", "Algeria")
        put("TUNISIA", "TN", "Tunisia")
        put("JORDAN", "JO", "Jordan")
        put("RUSSIA", "RU", "Russia", "Russian Federation")
        put("PORTUGAL", "PT", "Portugal")
        put("KARACHI", "PK", "Pakistan", "IN", "India", "BD", "Bangladesh", "AF", "Afghanistan")
        put("NORTH_AMERICA", "US", "USA", "United States", "United States of America", "CA", "Canada")
    }

    private fun norm(s: String) = s.trim().lowercase().replace(".", "").replace("-", " ")

    /** SIRAJ method id for a country name or ISO code; Muslim World League when unknown. */
    fun methodNameFor(country: String?): String =
        country?.let { methodByCountry[norm(it)] } ?: "MWL"

    /** AlAdhan method id (used only by the online fallback API). */
    fun getMethodForCountry(country: String?): Int = when (methodNameFor(country)) {
        "KARACHI" -> 1; "NORTH_AMERICA" -> 2; "UMM_AL_QURA" -> 4; "EGYPT" -> 5
        "GULF" -> 8; "KUWAIT" -> 9; "QATAR" -> 10; "SINGAPORE" -> 11; "TURKEY" -> 13
        "RUSSIA" -> 14; "DUBAI" -> 16; "JAKIM" -> 17; "TUNISIA" -> 18; "ALGERIA" -> 19
        "KEMENAG" -> 20; "MOROCCO" -> 21; "PORTUGAL" -> 22; "JORDAN" -> 23
        else -> 3
    }
}
