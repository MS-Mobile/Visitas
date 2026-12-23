package com.msmobile.visitas.extension

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DATE_FORMAT = "dd/MM/yyyy HH:mm"

/** Whether both fall on the same minute, the precision the user picks a visit time with. */
fun LocalDateTime.isSameMinuteAs(other: LocalDateTime): Boolean {
    return truncatedTo(ChronoUnit.MINUTES) == other.truncatedTo(ChronoUnit.MINUTES)
}

fun LocalDateTime.toString(locale: Locale): String {
    return DateTimeFormatter.ofPattern(DATE_FORMAT, locale).format(this)
}

fun String.fromString(locale: Locale): LocalDateTime {
    return DateTimeFormatter.ofPattern(DATE_FORMAT, locale).parse(this).run {
        LocalDateTime.from(this)
    }
}