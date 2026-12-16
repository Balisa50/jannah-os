package com.jannahos

/** SIRAJ speaks English, whatever the phone's own language. */
object Lang {
    val locale: java.util.Locale = java.util.Locale.ENGLISH
}

/** Pure: fills {0}, {1}... in [template] with [args]. */
fun fill(template: String, vararg args: Any?): String {
    var out = template
    args.forEachIndexed { i, a -> out = out.replace("{$i}", a?.toString().orEmpty()) }
    return out
}

/** On-screen text with its values filled in. */
fun tr(english: String, vararg args: Any?): String = fill(english, *args)
