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
    private val methodByCountry: Map<String, String> = HashMap<String, String>().apply {
        fun add(method: String, vararg keys: String) {
            for (k in keys) this[norm(k)] = method
        }

        add("UMM_AL_QURA", "SA", "SAU", "Saudi Arabia", "KSA", "YE", "Yemen")
        add("DUBAI", "AE", "ARE", "UAE", "United Arab Emirates")
        add("KUWAIT", "KW", "Kuwait")
        add("QATAR", "QA", "Qatar")
        add("GULF", "BH", "Bahrain", "OM", "Oman")
        add("EGYPT", "EG", "Egypt", "SD", "Sudan", "LY", "Libya")
        add("TURKEY", "TR", "TUR", "Turkey", "Türkiye", "Turkiye")
        add("JAKIM", "MY", "Malaysia", "BN", "Brunei")
        add("KEMENAG", "ID", "Indonesia")
        add("SINGAPORE", "SG", "Singapore")
        add("MOROCCO", "MA", "Morocco")
        add("ALGERIA", "DZ", "Algeria")
        add("TUNISIA", "TN", "Tunisia")
        add("JORDAN", "JO", "Jordan")
        add("RUSSIA", "RU", "Russia", "Russian Federation")
        add("PORTUGAL", "PT", "Portugal")
        add("KARACHI", "PK", "Pakistan", "IN", "India", "BD", "Bangladesh", "AF", "Afghanistan")
        add("NORTH_AMERICA", "US", "USA", "United States", "United States of America", "CA", "Canada")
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
