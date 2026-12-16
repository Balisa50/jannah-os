package com.jannahos

import android.content.Context
import java.io.Reader
import java.text.Normalizer

/** Every country and its cities, on the phone, from GeoNames (licenses/GeoNames-NOTICE.txt). Works offline. */
class Cities(val countries: List<Country>) {
    class City(val name: String, val region: String, val lat: Double, val lon: Double, val thousands: Int, val key: String)
    /** [cities] are biggest first. */
    class Country(val name: String, val key: String, val cities: List<City>)
    class Hit(val city: City, val country: Country)

    fun countriesMatching(query: String): List<Country> = fold(query).let { q -> countries.filter { startsAWord(it.key, q) } }

    /** Whole words first, then the biggest. Only inside [within] when a country is chosen. */
    fun search(query: String, within: Country? = null, limit: Int = 60): List<Hit> {
        val q = fold(query)
        if (q.isEmpty()) return emptyList()
        return (within?.let { listOf(it) } ?: countries)
            .flatMap { c -> c.cities.filter { startsAWord(it.key, q) }.map { Hit(it, c) } }
            .sortedWith(compareByDescending<Hit> { " ${it.city.key} ".contains(" $q ") }.thenByDescending { it.city.thousands })
            .take(limit)
    }

    companion object {
        @Volatile private var loaded: Cities? = null

        /** Reads the list once; call away from the main thread. */
        fun load(c: Context): Cities = loaded ?: synchronized(this) {
            loaded ?: c.applicationContext.assets.open("cities.txt").reader().use { parse(it) }.also { loaded = it }
        }

        /** "#Country" lines, each followed by its cities: name|region|lat|lon|population in thousands|plain spelling. */
        fun parse(r: Reader): Cities {
            val out = ArrayList<Country>(250)
            var name = ""
            var cities = ArrayList<City>()
            fun close() { if (name.isNotEmpty()) out += Country(name, fold(name), cities) }
            r.forEachLine { l ->
                if (l.startsWith("#")) { close(); name = l.substring(1); cities = ArrayList() }
                else {
                    val p = l.split('|')
                    if (p.size == 6) cities += City(p[0], p[1], p[2].toDouble(), p[3].toDouble(), p[4].toInt(), fold(p[5].ifEmpty { p[0] }))
                }
            }
            close()
            return Cities(out)
        }

        private val marks = Regex("\\p{Mn}+")

        /** Pure: small letters, no accents, punctuation as spaces, so "sao paulo" finds São Paulo. */
        fun fold(s: String): String {
            val plain = if (s.all { it.code < 128 }) s else Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "")
            val b = StringBuilder(plain.length)
            for (ch in plain) when {
                ch.isLetterOrDigit() -> b.append(ch.lowercaseChar())
                ch == '\'' || ch == '’' || ch == '‘' || ch == '`' -> Unit
                b.isNotEmpty() && b.last() != ' ' -> b.append(' ')
            }
            return b.toString().trim()
        }

        private fun startsAWord(key: String, q: String) = key.startsWith(q) || key.contains(" $q")
    }
}
