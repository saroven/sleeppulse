package com.sleeppulse.app.domain

enum class SleepStage {
    AWAKE,
    LIGHT,
    DEEP;

    companion object {
        fun fromName(name: String): SleepStage =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

enum class TrackingMode(val label: String, val subtitle: String) {
    HYBRID("Hybrid", "Mic + Motion (Best accuracy)"),
    ACCELEROMETER("Motion", "Mattress movement only"),
    MICROPHONE("Mic", "Sound energy only");

    companion object {
        fun fromName(name: String): TrackingMode =
            entries.firstOrNull { it.name == name } ?: HYBRID
    }
}

enum class AmbientSound(val label: String, val description: String) {
    OFF("Off", "Silent"),
    WHITE_NOISE("White Noise", "Soft filtered static"),
    BROWN_NOISE("Brown Noise", "Deep warm rumble"),
    RAIN("Rain", "Steady rainfall ambience"),
    OCEAN("Ocean", "Gentle rolling waves");

    companion object {
        fun fromName(name: String): AmbientSound =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}

object LifestyleTags {
    val ALL: List<String> = listOf(
        "Caffeine",
        "Exercise",
        "Late Meal",
        "Stress",
        "Screen Time",
        "Alcohol",
        "Nap",
        "Reading",
        "Cold Room",
        "Meditation"
    )

    fun parse(raw: String): Set<String> =
        raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun serialize(tags: Set<String>): String =
        tags.map { it.trim() }
            .filter { it.isNotEmpty() }
            .sorted()
            .joinToString(",")
}

enum class MoodRating(val value: Int, val label: String) {
    TERRIBLE(1, "Exhausted"),
    POOR(2, "Tired"),
    OKAY(3, "Okay"),
    GOOD(4, "Rested"),
    GREAT(5, "Energized");

    companion object {
        fun fromValue(value: Int?): MoodRating? =
            entries.firstOrNull { it.value == value }
    }
}
