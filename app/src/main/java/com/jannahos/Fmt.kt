package com.jannahos

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date

/** Times and dates in the language the person chose, not the phone's. */
object Fmt {
    fun time(c: Context, at: Long): String =
        SimpleDateFormat(if (android.text.format.DateFormat.is24HourFormat(c)) "HH:mm" else "h:mm a", Lang.locale).format(Date(at))

    fun day(at: Long): String = SimpleDateFormat("EEEE d MMMM", Lang.locale).format(Date(at))
}
