package com.sleeppulse.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sleep_sessions")
data class SleepSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val targetAlarmMillis: Long,
    val wakeWindowMinutes: Int,
    val triggeredAtMillis: Long? = null,
    val wakeReason: String = "",
    val trackingMode: String = "HYBRID",
    val sleepScore: Int? = null,
    val deepSleepMinutes: Int = 0,
    val lightSleepMinutes: Int = 0,
    val awakeMinutes: Int = 0,
    val snoreEventsCount: Int = 0,
    val moodRating: Int? = null,
    val tags: String = "",
    val notes: String = ""
)
