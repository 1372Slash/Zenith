package com.etrisad.zenith.data.model

import com.squareup.moshi.JsonClass
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

@JsonClass(generateAdapter = true)
data class AlarmSoundItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: String? = null,
    val name: String = "Default Alarm",
    val source: String = SOURCE_DEFAULT
) {
    companion object {
        const val SOURCE_DEFAULT = "default"
        const val SOURCE_SYSTEM = "system"
        const val SOURCE_FILE = "file"

        fun defaultSound(name: String = "Default Alarm"): AlarmSoundItem =
            AlarmSoundItem(
                id = UUID.randomUUID().toString(),
                uri = null,
                name = name,
                source = SOURCE_DEFAULT
            )
    }
}

object AlarmSoundRotator {
    data class PickResult(
        val picked: AlarmSoundItem,
        val updatedPlayedIds: Set<String>
    )

    /**
     * Picks the next sound from [soundList] without repeating any sound whose ID is
     * already in [playedSoundIds]. Once all sounds have been played, resets the cycle
     * and starts fresh.
     */
    fun pickNext(
        soundList: List<AlarmSoundItem>,
        playedSoundIds: Set<String>,
        random: Random = Random.Default
    ): PickResult? {
        if (soundList.isEmpty()) return null
        if (soundList.size == 1) {
            val only = soundList.first()
            return PickResult(picked = only, updatedPlayedIds = setOf(only.id))
        }
        val validIds = soundList.map { it.id }.toSet()
        val validPlayed = playedSoundIds.intersect(validIds)
        val remaining = soundList.filter { it.id !in validPlayed }
        return if (remaining.isEmpty()) {
            val picked = soundList[random.nextInt(soundList.size)]
            PickResult(picked = picked, updatedPlayedIds = setOf(picked.id))
        } else {
            val picked = remaining[random.nextInt(remaining.size)]
            PickResult(picked = picked, updatedPlayedIds = validPlayed + picked.id)
        }
    }
}

@JsonClass(generateAdapter = true)
data class AlarmItem(
    val id: Long,
    val hour: Int = 7,
    val minute: Int = 0,
    val second: Int = 0,
    val name: String = "Alarm",
    val enabled: Boolean = true,
    val days: Set<Int> = emptySet(),
    val soundUri: String? = null,
    val soundList: List<AlarmSoundItem> = emptyList(),
    val playedSoundIds: Set<String> = emptySet(),
    val soundEnabled: Boolean = true,
    val autoRepeatEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val snoozeDurationMinutes: Int = 5,
    val snoozeMaxCount: Int = 3,
    val gradualVolumeEnabled: Boolean = false,
    val gradualVolumeDurationSeconds: Int = 30,
    val mathChallengeEnabled: Boolean = false,
    val dismissTaskTypeNames: Set<String> = emptySet(),
    val alarmVolume: Float = 1.0f,
    val ttsEnabled: Boolean = false,
    val ttsCustomPhrase: String? = null,
    val ttsLanguage: String? = null,
    val ttsTalkAfterSeconds: Int = 0,
    val ttsRepeatCount: Int = 0,
    val ttsIntervalSeconds: Int = 3,
    val preventVolumeDrop: Boolean = false,
    val wakeUpAppPackageNames: List<String> = emptyList(),
    val wakeUpAppDurationSeconds: Int = 120,
    val neuroWakeConfig: NeuroWakeConfig = NeuroWakeConfig()
) {
    val timeString: String
        get() = String.format(java.util.Locale.US, "%02d:%02d", hour, minute)

    val detailedTimeString: String
        get() = if (second > 0) {
            String.format(java.util.Locale.US, "%02d:%02d:%02d", hour, minute, second)
        } else {
            timeString
        }

    val effectiveSoundList: List<AlarmSoundItem>
        get() = when {
            soundList.isNotEmpty() -> soundList
            soundUri != null -> listOf(
                AlarmSoundItem(
                    id = "legacy_${soundUri.hashCode()}",
                    uri = soundUri,
                    name = "Custom Sound",
                    source = if (soundUri.startsWith("content://media/")) {
                        AlarmSoundItem.SOURCE_SYSTEM
                    } else {
                        AlarmSoundItem.SOURCE_FILE
                    }
                )
            )
            else -> emptyList()
        }

    val daysLabel: String
        get() {
            if (days.isEmpty()) return "Once"
            val names = mapOf(1 to "Sun", 2 to "Mon", 3 to "Tue", 4 to "Wed", 5 to "Thu", 6 to "Fri", 7 to "Sat")
            if (days.size == 7) return "Every day"
            return days.sorted().mapNotNull { names[it] }.joinToString(" ")
        }

    companion object {
        private val idCounter = AtomicLong(System.currentTimeMillis())

        fun createNew(hour: Int = 7, minute: Int = 0, name: String = "Alarm", second: Int = 0) =
            AlarmItem(id = idCounter.getAndIncrement(), hour = hour, minute = minute, second = second, name = name)

        fun nextName(existingAlarms: List<AlarmItem>): String {
            val takenNumbers = existingAlarms.mapNotNull { alarm ->
                val match = Regex("""^Alarm #(\d+)$""").find(alarm.name)
                match?.groupValues?.get(1)?.toIntOrNull()
            }.toSet()
            var num = 1
            while (num in takenNumbers) num++
            return "Alarm #$num"
        }
    }
}
