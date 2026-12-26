package com.sleeppulse.app.ui.components

import android.content.Context
import android.text.format.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {
    fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

    fun formatClock(context: Context, millis: Long): String {
        val pattern = if (is24Hour(context)) "HH:mm" else "h:mm a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    fun formatClockCompact(context: Context, millis: Long): String {
        val pattern = if (is24Hour(context)) "HH:mm" else "h:mm"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    fun formatAmPm(context: Context, millis: Long): String {
        if (is24Hour(context)) return ""
        return SimpleDateFormat("a", Locale.getDefault()).format(Date(millis))
    }

    fun formatWindowRange(context: Context, targetMillis: Long, windowMinutes: Int): String {
        if (windowMinutes <= 0) return formatClock(context, targetMillis)
        val start = targetMillis - windowMinutes * 60_000L
        return if (is24Hour(context)) {
            "${formatClock(context, start)} – ${formatClock(context, targetMillis)}"
        } else {
            "${formatClockCompact(context, start)} – ${formatClock(context, targetMillis)}"
        }
    }

    fun formatDuration(totalMinutes: Long): String {
        val safe = maxOf(0L, totalMinutes)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
