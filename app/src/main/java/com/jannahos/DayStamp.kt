package com.jannahos

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Today's local date as yyyy-MM-dd, used to reset once-a-day prompts. */
object DayStamp {
    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
