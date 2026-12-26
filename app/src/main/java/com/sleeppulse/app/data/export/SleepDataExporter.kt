package com.sleeppulse.app.data.export

import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Kotlin CSV and JSON exporter for sleep sessions and optional epoch series.
 * Kept free of Android framework dependencies so it can be unit-tested cleanly on the JVM.
 */
object SleepDataExporter {

    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    fun formatTimestamp(millis: Long?): String {
        if (millis == null) return ""
        return isoFormat.format(Date(millis))
    }

    fun toCsv(sessions: List<SleepSessionEntity>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "id,start_time,end_time,duration_minutes,sleep_score,deep_minutes,light_minutes," +
                "awake_minutes,snore_events,tracking_mode,target_alarm,wake_window_minutes," +
                "woke_at,wake_reason,mood_rating,tags,notes"
        )
        sessions.forEach { s ->
            val durationMin = if (s.endTimeMillis != null && s.endTimeMillis >= s.startTimeMillis) {
                ((s.endTimeMillis - s.startTimeMillis) / 60_000L).toString()
            } else {
                ""
            }
            val row = listOf(
                s.id.toString(),
                formatTimestamp(s.startTimeMillis),
                formatTimestamp(s.endTimeMillis),
                durationMin,
                s.sleepScore?.toString() ?: "",
                s.deepSleepMinutes.toString(),
                s.lightSleepMinutes.toString(),
                s.awakeMinutes.toString(),
                s.snoreEventsCount.toString(),
                s.trackingMode,
                formatTimestamp(s.targetAlarmMillis),
                s.wakeWindowMinutes.toString(),
                formatTimestamp(s.triggeredAtMillis),
                s.wakeReason,
                s.moodRating?.toString() ?: "",
                s.tags,
                s.notes
            )
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun toJson(
        sessions: List<SleepSessionEntity>,
        epochsBySession: Map<Long, List<SleepEpochEntity>> = emptyMap(),
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"app\": \"SleepPulse\",\n")
        sb.append("  \"schemaVersion\": 1,\n")
        sb.append("  \"exportedAt\": ").append(jsonString(formatTimestamp(exportedAtMillis))).append(",\n")
        sb.append("  \"sessionCount\": ").append(sessions.size).append(",\n")
        sb.append("  \"sessions\": [\n")
        sessions.forEachIndexed { idx, s ->
            val durationMin = if (s.endTimeMillis != null && s.endTimeMillis >= s.startTimeMillis) {
                (s.endTimeMillis - s.startTimeMillis) / 60_000L
            } else {
                null
            }
            val tagList = s.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            sb.append("    {\n")
            sb.append("      \"id\": ").append(s.id).append(",\n")
            sb.append("      \"startTime\": ").append(jsonString(formatTimestamp(s.startTimeMillis))).append(",\n")
            sb.append("      \"endTime\": ").append(jsonNullableString(s.endTimeMillis?.let { formatTimestamp(it) })).append(",\n")
            sb.append("      \"durationMinutes\": ").append(durationMin ?: "null").append(",\n")
            sb.append("      \"targetAlarm\": ").append(jsonString(formatTimestamp(s.targetAlarmMillis))).append(",\n")
            sb.append("      \"wakeWindowMinutes\": ").append(s.wakeWindowMinutes).append(",\n")
            sb.append("      \"wokeAt\": ").append(jsonNullableString(s.triggeredAtMillis?.let { formatTimestamp(it) })).append(",\n")
            sb.append("      \"wakeReason\": ").append(jsonString(s.wakeReason)).append(",\n")
            sb.append("      \"trackingMode\": ").append(jsonString(s.trackingMode)).append(",\n")
            sb.append("      \"sleepScore\": ").append(s.sleepScore ?: "null").append(",\n")
            sb.append("      \"deepSleepMinutes\": ").append(s.deepSleepMinutes).append(",\n")
            sb.append("      \"lightSleepMinutes\": ").append(s.lightSleepMinutes).append(",\n")
            sb.append("      \"awakeMinutes\": ").append(s.awakeMinutes).append(",\n")
            sb.append("      \"snoreEventsCount\": ").append(s.snoreEventsCount).append(",\n")
            sb.append("      \"moodRating\": ").append(s.moodRating ?: "null").append(",\n")
            sb.append("      \"tags\": [").append(tagList.joinToString(", ") { jsonString(it) }).append("],\n")
            sb.append("      \"notes\": ").append(jsonString(s.notes))

            val epochs = epochsBySession[s.id]
            if (epochs != null) {
                sb.append(",\n      \"epochs\": [\n")
                epochs.forEachIndexed { eIdx, e ->
                    sb.append("        {")
                    sb.append("\"timestamp\": ").append(jsonString(formatTimestamp(e.timestampMillis))).append(", ")
                    sb.append("\"stage\": ").append(jsonString(e.stage.name)).append(", ")
                    sb.append("\"movement\": ").append(String.format(Locale.US, "%.3f", e.movementIndex)).append(", ")
                    sb.append("\"audioDb\": ").append(String.format(Locale.US, "%.1f", e.audioEnergyDb)).append(", ")
                    sb.append("\"snore\": ").append(String.format(Locale.US, "%.3f", e.snoreLikelihood))
                    sb.append("}")
                    if (eIdx < epochs.lastIndex) sb.append(",")
                    sb.append("\n")
                }
                sb.append("      ]\n")
            } else {
                sb.append("\n")
            }
            sb.append("    }")
            if (idx < sessions.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]\n")
        sb.append("}\n")
        return sb.toString()
    }

    internal fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    internal fun jsonString(value: String): String {
        val escaped = buildString(value.length + 2) {
            append('"')
            for (ch in value) {
                when (ch) {
                    '"' -> append("\\\"")
                    '\\' -> append("\\\\")
                    '\b' -> append("\\b")
                    '\u000C' -> append("\\f")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> {
                        if (ch.code < 0x20) {
                            append(String.format(Locale.US, "\\u%04x", ch.code))
                        } else {
                            append(ch)
                        }
                    }
                }
            }
            append('"')
        }
        return escaped
    }

    private fun jsonNullableString(value: String?): String =
        if (value == null) "null" else jsonString(value)
}
