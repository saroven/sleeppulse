package com.sleeppulse.app.data.local

import androidx.room.TypeConverter
import com.sleeppulse.app.domain.SleepStage

class SleepTypeConverters {
    @TypeConverter
    fun fromSleepStage(stage: SleepStage): String = stage.name

    @TypeConverter
    fun toSleepStage(value: String): SleepStage = SleepStage.fromName(value)
}
