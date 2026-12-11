package com.jannahos.siraj.ai

/**
 * Conservative local gate: general-purpose models are not used to generate
 * Islamic rulings, scripture interpretation or authenticity claims.
 * This is a safety boundary, not a semantic classifier.
 */
object SirajConversationPolicy {
    private val religiousIntentPhrases = listOf(
        "islamic ruling", "fiqh", "fatwa", "hadith", "quran", "surah", "ayah",
        "tafsir", "sunnah", "halal", "haram", "is it permissible", "is it allowed in islam",
        "is this permissible", "is this allowed in islam", "prayer time", "prayer times",
        "salah", "salat", "wudu", "wudhu", "ghusl", "zakat", "ramadan", "fasting",
        "is it sinful", "is this a sin", "prophet muhammad", "the prophet", "allah",
        "according to islam", "in islam", "islamic guidance", "islamic perspective",
        "islamic teaching", "what is islam", "explain islam",
        "dua", "du'a", "adhkar", "jibril", "jibreel", "gabriel", "sahaba", "companions of the prophet"
    )

    /** What the general model replies when a question needs SIRAJ's religious sources. */
    const val SOURCES_NEEDED = "SOURCES_NEEDED"

    fun isReligiousRequest(input: String): Boolean {
        val normalized = input.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}' ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return religiousIntentPhrases.any { phrase ->
            normalized == phrase || normalized.contains(phrase)
        }
    }

    const val GENERAL_ASSISTANT_SYSTEM_PROMPT =
        "You are SIRAJ, a concise and useful general-purpose assistant. " +
        "Help with ordinary learning, writing, coding, planning and everyday questions. " +
        "Never answer questions about Islam, the Quran, hadith, the prophets, angels or religious rulings " +
        "from your own knowledge: for any such question reply with exactly SOURCES_NEEDED and nothing else, " +
        "so SIRAJ can answer from its verified sources. " +
        "Use plain text with short paragraphs; simple **bold** and - bullet lists are fine. " +
        "Never claim to have taken an action on the user's device."
}
