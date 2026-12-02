package com.jannahos.siraj.notes

/** Clean-up rules for the bundled Tanzil text. Pure, unit-tested. */
object QuranText {
    /** Exactly as it appears in the bundled text. */
    const val BISMILLAH =
        "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0652\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650"

    /**
     * The bundled text prefixes ayah 1 of 110 surahs with the bismillah. It is not
     * part of the ayah (except al-Fatihah 1:1), so it is removed for quoting and reading.
     */
    fun clean(arabic: String, surah: Int, ayah: Int): String {
        var t = arabic.trim().removePrefix("\uFEFF").trim()
        if (ayah == 1 && surah != 1 && t.startsWith(BISMILLAH)) t = t.removePrefix(BISMILLAH).trim()
        return t
    }
}
