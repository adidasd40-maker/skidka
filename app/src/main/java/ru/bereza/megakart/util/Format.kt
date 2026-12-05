package ru.bereza.megakart.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {

    private val dateTime = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("ru"))
    private val dateOnly = SimpleDateFormat("d MMMM yyyy", Locale("ru"))
    private val shortDate = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))

    fun dateTime(timestamp: Long): String =
        if (timestamp <= 0L) "—" else dateTime.format(Date(timestamp))

    fun date(timestamp: Long): String =
        if (timestamp <= 0L) "—" else dateOnly.format(Date(timestamp))

    fun short(timestamp: Long): String =
        if (timestamp <= 0L) "—" else shortDate.format(Date(timestamp))

    fun bytes(value: Long): String = when {
        value <= 0L -> "—"
        value >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f ГБ", value / 1073741824.0)
        value >= 1024L * 1024L -> String.format(Locale.US, "%.1f МБ", value / 1048576.0)
        value >= 1024L -> String.format(Locale.US, "%.0f КБ", value / 1024.0)
        else -> "$value Б"
    }

    /** Группировка номера карты по четыре символа для удобного чтения. */
    fun groupNumber(value: String): String {
        val clean = value.trim()
        if (clean.length < 8) return clean
        return clean.chunked(4).joinToString(" ")
    }

    fun tail(value: String, count: Int = 4): String =
        if (value.length <= count) value else "•••• " + value.takeLast(count)

    /** Русские формы множественного числа: 1 карта, 2 карты, 5 карт. */
    fun plural(count: Int, one: String, few: String, many: String): String {
        val mod100 = count % 100
        val mod10 = count % 10
        return when {
            mod100 in 11..14 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
    }
}
