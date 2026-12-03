package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DateChipItem(
  val dateIso: String,
  val dayShort: String,
  val dayNumber: String,
  val monthShort: String,
  val isToday: Boolean,
)

object DateUtils {
  private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

  private fun displayDateFormat() = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())

  private fun shortDateFormat() = SimpleDateFormat("MMM d", Locale.getDefault())

  private fun dateTimeFormat() = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())

  fun todayIso(): String = isoFormat().format(Date())

  fun addDaysIso(daysFromToday: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
    return isoFormat().format(cal.time)
  }

  fun epochMillisToIso(utcMillis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    return fmt.format(Date(utcMillis))
  }

  fun isoToUtcMidnightMillis(dateIso: String): Long {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    return try {
      fmt.parse(dateIso)?.time ?: System.currentTimeMillis()
    } catch (_: Exception) {
      System.currentTimeMillis()
    }
  }

  fun formatTime12Hour(hourOfDay: Int, minute: Int): String {
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
      }
    return SimpleDateFormat("hh:mm a", Locale.US).format(cal.time)
  }

  fun parseHourMinute(timeRaw: String): Pair<Int, Int> {
    val cleaned = timeRaw.trim().uppercase(Locale.US)
    val patterns = listOf("h:mm a", "hh:mm a", "h:mma", "hh:mma", "H:mm", "HH:mm")
    for (pattern in patterns) {
      try {
        val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
        val parsed = fmt.parse(cleaned)
        if (parsed != null) {
          val cal = Calendar.getInstance().apply { time = parsed }
          return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
        }
      } catch (_: Exception) {
        // Try next pattern
      }
    }
    return 10 to 0
  }

  fun upcomingDateChips(daysCount: Int = 14): List<DateChipItem> {
    val today = todayIso()
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val numFmt = SimpleDateFormat("d", Locale.getDefault())
    val monFmt = SimpleDateFormat("MMM", Locale.getDefault())

    return (0 until daysCount).map { offset ->
      val cal = Calendar.getInstance()
      cal.add(Calendar.DAY_OF_YEAR, offset)
      val date = cal.time
      val iso = isoFormat().format(date)
      DateChipItem(
        dateIso = iso,
        dayShort = dayFmt.format(date),
        dayNumber = numFmt.format(date),
        monthShort = monFmt.format(date),
        isToday = iso == today,
      )
    }
  }

  fun formatDisplayDate(dateIso: String): String {
    val today = todayIso()
    val tomorrow = addDaysIso(1)
    if (dateIso == today) return "Today"
    if (dateIso == tomorrow) return "Tomorrow"
    return try {
      val parsed = isoFormat().parse(dateIso)
      if (parsed != null) displayDateFormat().format(parsed) else dateIso
    } catch (_: Exception) {
      dateIso
    }
  }

  fun formatShortDate(dateIso: String): String {
    if (dateIso == todayIso()) return "Today"
    return try {
      val parsed = isoFormat().parse(dateIso)
      if (parsed != null) shortDateFormat().format(parsed) else dateIso
    } catch (_: Exception) {
      dateIso
    }
  }

  fun formatTimestamp(timestampMillis: Long): String {
    val date = if (timestampMillis > 0L) Date(timestampMillis) else Date()
    return dateTimeFormat().format(date)
  }

  fun formatCurrency(amount: Double): String {
    return NumberFormat.getCurrencyInstance(Locale.getDefault()).format(amount)
  }
}
