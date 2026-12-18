package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object VietnameseDateTimeUtils {
    val vietnameseLocale: Locale = Locale.Builder().setLanguage("vi").setRegion("VN").build()
    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun todayUtcMidnightMillis(): Long {
        val local = Calendar.getInstance()
        return dateToUtcMidnightMillis(
            year = local.get(Calendar.YEAR),
            month1Based = local.get(Calendar.MONTH) + 1,
            dayOfMonth = local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun dateToUtcMidnightMillis(year: Int, month1Based: Int, dayOfMonth: Int): Long {
        return Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun addDaysUtc(utcMidnightMillis: Long, days: Int): Long {
        return Calendar.getInstance(utcTimeZone).apply {
            timeInMillis = utcMidnightMillis
            add(Calendar.DAY_OF_MONTH, days)
        }.timeInMillis
    }

    fun getYearMonthDayUtc(utcMidnightMillis: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcMidnightMillis }
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun isSameMonthDayPreviousYear(
        eventDateMillis: Long,
        referenceTodayMillis: Long = todayUtcMidnightMillis()
    ): Boolean {
        val (eventY, eventM, eventD) = getYearMonthDayUtc(eventDateMillis)
        val (todayY, todayM, todayD) = getYearMonthDayUtc(referenceTodayMillis)
        return eventM == todayM && eventD == todayD && eventY < todayY
    }

    fun yearsAgoLabelVi(
        eventDateMillis: Long,
        referenceTodayMillis: Long = todayUtcMidnightMillis()
    ): String {
        val (eventY, _, _) = getYearMonthDayUtc(eventDateMillis)
        val (todayY, _, _) = getYearMonthDayUtc(referenceTodayMillis)
        val diff = (todayY - eventY).coerceAtLeast(1)
        return "$diff năm trước • ${formatDateDdMmYyyy(eventDateMillis)}"
    }

    private val ddMmYyyyFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("dd/MM/yyyy", vietnameseLocale).apply {
            timeZone = utcTimeZone
        }
    }
    private val instantDateTimeFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("dd/MM/yyyy HH:mm", vietnameseLocale)
    }
    private val instantTime24hFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm", vietnameseLocale)
    }

    fun formatDateDdMmYyyy(utcMidnightMillis: Long): String {
        return ddMmYyyyFormatter.get()!!.format(Date(utcMidnightMillis))
    }

    fun formatFullDateVi(utcMidnightMillis: Long): String {
        val weekday = getVietnameseWeekdayFull(utcMidnightMillis)
        return "$weekday, ${formatDateDdMmYyyy(utcMidnightMillis)}"
    }

    fun formatJournalGroupHeader(utcMidnightMillis: Long): String {
        val today = todayUtcMidnightMillis()
        val yesterday = addDaysUtc(today, -1)
        val tomorrow = addDaysUtc(today, 1)
        val formatted = formatDateDdMmYyyy(utcMidnightMillis)
        return when (utcMidnightMillis) {
            today -> "Hôm nay • $formatted"
            yesterday -> "Hôm qua • $formatted"
            tomorrow -> "Ngày mai • $formatted"
            else -> "${getVietnameseWeekdayFull(utcMidnightMillis)}, $formatted"
        }
    }

    fun formatTodayHeaderVi(): String {
        val today = todayUtcMidnightMillis()
        return "${getVietnameseWeekdayFull(today)}, ${formatDateDdMmYyyy(today)}"
    }

    fun formatInstantDateTime(epochMillis: Long): String {
        return instantDateTimeFormatter.get()!!.format(Date(epochMillis))
    }

    fun formatInstantTime24h(epochMillis: Long): String {
        return instantTime24hFormatter.get()!!.format(Date(epochMillis))
    }

    fun formatJournalPostTimestampVi(
        eventDateMillis: Long,
        eventTime: String?,
        createdAtMillis: Long
    ): String {
        val weekday = getVietnameseWeekdayFull(eventDateMillis)
        val dateText = formatDateDdMmYyyy(eventDateMillis)
        val timeText = eventTime?.takeIf { it.isNotBlank() }
            ?: if (createdAtMillis > 0L) formatInstantTime24h(createdAtMillis) else null
        return if (!timeText.isNullOrBlank()) {
            "$weekday, $dateText, $timeText"
        } else {
            "$weekday, $dateText"
        }
    }

    fun formatTime24h(hour: Int, minute: Int): String {
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun parseTime24h(timeStr: String?): Pair<Int, Int>? {
        if (timeStr.isNullOrBlank()) return null
        val parts = timeStr.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h to m
    }

    fun getVietnameseWeekdayFull(utcMidnightMillis: Long): String {
        val cal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcMidnightMillis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            Calendar.SATURDAY -> "Thứ Bảy"
            Calendar.SUNDAY -> "Chủ Nhật"
            else -> ""
        }
    }

    val weekdayShortLabelsMondayFirst: List<String> = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    fun monthTitleVi(year: Int, month1Based: Int): String {
        return "Tháng $month1Based, $year"
    }

    fun monthRangeUtc(year: Int, month1Based: Int): Pair<Long, Long> {
        val start = dateToUtcMidnightMillis(year, month1Based, 1)
        val cal = Calendar.getInstance(utcTimeZone).apply {
            timeInMillis = start
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val end = dateToUtcMidnightMillis(year, month1Based, maxDay)
        return start to end
    }

    /**
     * Returns 42 cells (6 weeks x 7 days, Monday first) representing the month grid.
     * Null entries are leading/trailing empty cells outside the current month.
     */
    fun buildMonthGridDays(year: Int, month1Based: Int): List<CalendarDayCell?> {
        val cal = Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        // Map Calendar.MONDAY(2)->0 .. Calendar.SUNDAY(1)->6
        val leadingEmptyCount = when (firstDayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }

        val cells = mutableListOf<CalendarDayCell?>()
        repeat(leadingEmptyCount) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(
                CalendarDayCell(
                    dayOfMonth = day,
                    utcMidnightMillis = dateToUtcMidnightMillis(year, month1Based, day)
                )
            )
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}

data class CalendarDayCell(
    val dayOfMonth: Int,
    val utcMidnightMillis: Long
)

data class TearOffDateParts(
    val dayText: String,
    val monthText: String,
    val weekdayShortText: String,
    val yearText: String?
)

fun VietnameseDateTimeUtils.formatTearOffDateParts(
    utcMidnightMillis: Long,
    referenceTodayMillis: Long = todayUtcMidnightMillis()
): TearOffDateParts {
    val (year, month, day) = getYearMonthDayUtc(utcMidnightMillis)
    val (currentYear, _, _) = getYearMonthDayUtc(referenceTodayMillis)
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMidnightMillis }
    val weekdayShort = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "T.Hai"
        Calendar.TUESDAY -> "T.Ba"
        Calendar.WEDNESDAY -> "T.Tư"
        Calendar.THURSDAY -> "T.Năm"
        Calendar.FRIDAY -> "T.Sáu"
        Calendar.SATURDAY -> "T.Bảy"
        Calendar.SUNDAY -> "C.Nhật"
        else -> ""
    }
    return TearOffDateParts(
        dayText = String.format(Locale.US, "%02d", day),
        monthText = "THG $month",
        weekdayShortText = weekdayShort,
        yearText = if (year != currentYear) year.toString() else null
    )
}
