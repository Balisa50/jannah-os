package com.jannahos

import android.content.Context

/**
 * English and Arabic. Every user-facing string goes through [tr] with its English text as
 * the key; Arabic comes from [ArabicText]. Placeholders are {0}, {1}... so word order can
 * change per language. The Arabic is a draft and must be reviewed by a fluent speaker
 * before release (docs/ARABIC_REVIEW.md).
 */
object Lang {
    enum class Language(val label: String, val code: String, val rtl: Boolean) {
        EN("English", "en", false),
        AR("العربية", "ar", true)
    }

    private const val PREFS = "siraj_language"

    private val state = androidx.compose.runtime.mutableStateOf(Language.EN)
    var current: Language
        get() = state.value
        private set(v) { state.value = v }

    val locale: java.util.Locale
        get() = if (current == Language.AR) java.util.Locale.forLanguageTag("ar-u-nu-latn")
        else java.util.Locale.getDefault().let { if (it.language == "ar") java.util.Locale.ENGLISH else it }

    fun load(c: Context) {
        current = runCatching {
            Language.valueOf(c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lang", null)!!)
        }.getOrElse { if (java.util.Locale.getDefault().language == "ar") Language.AR else Language.EN }
    }

    fun set(c: Context, l: Language) {
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lang", l.name).apply()
        current = l
    }

    val rtl: Boolean get() = current.rtl
}

/** Pure: fills {0}, {1}... in [template] with [args]. */
fun fill(template: String, vararg args: Any?): String {
    var out = template
    args.forEachIndexed { i, a -> out = out.replace("{$i}", a?.toString().orEmpty()) }
    return out
}

/** The string in the person's language; English text is the key. */
fun tr(english: String, vararg args: Any?): String {
    if (Lang.current != Lang.Language.AR) return fill(english, *args)
    val template = ArabicText.map[english] ?: english
    // Known words filled in (prayer names like "Asr") are translated too.
    val translated = args.map { a -> if (a is String) ArabicText.map[a] ?: a else a }.toTypedArray()
    return fill(template, *translated)
}
