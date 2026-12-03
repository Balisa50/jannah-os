package com.jannahos

/**
 * The time Today and the widget show. Real time in the app; screenshot tests set
 * [override] to render each prayer of the day.
 */
object SirajClock {
    @Volatile var override: Long? = null
    fun now(): Long = override ?: System.currentTimeMillis()
}
