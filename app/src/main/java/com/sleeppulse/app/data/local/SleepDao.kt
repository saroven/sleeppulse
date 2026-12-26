package com.sleeppulse.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SleepSessionEntity): Long

    @Update
    suspend fun updateSession(session: SleepSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpoch(epoch: SleepEpochEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpochs(epochs: List<SleepEpochEntity>)

    @Query("SELECT * FROM sleep_sessions WHERE endTimeMillis IS NULL ORDER BY startTimeMillis DESC LIMIT 1")
    suspend fun getActiveSession(): SleepSessionEntity?

    @Query("SELECT * FROM sleep_sessions WHERE endTimeMillis IS NULL ORDER BY startTimeMillis DESC LIMIT 1")
    fun observeActiveSession(): Flow<SleepSessionEntity?>

    @Query("SELECT * FROM sleep_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): SleepSessionEntity?

    @Query("SELECT * FROM sleep_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSessionById(sessionId: Long): Flow<SleepSessionEntity?>

    @Query("SELECT * FROM sleep_sessions WHERE endTimeMillis IS NOT NULL ORDER BY startTimeMillis DESC")
    fun observeCompletedSessions(): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_sessions WHERE endTimeMillis IS NOT NULL ORDER BY startTimeMillis DESC")
    suspend fun getCompletedSessions(): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_epochs WHERE sessionId = :sessionId ORDER BY timestampMillis ASC")
    fun observeEpochsForSession(sessionId: Long): Flow<List<SleepEpochEntity>>

    @Query("SELECT * FROM sleep_epochs WHERE sessionId = :sessionId ORDER BY timestampMillis ASC")
    suspend fun getEpochsForSession(sessionId: Long): List<SleepEpochEntity>

    @Query("SELECT * FROM sleep_epochs ORDER BY timestampMillis ASC")
    suspend fun getAllEpochs(): List<SleepEpochEntity>

    @Query("UPDATE sleep_sessions SET moodRating = :mood, tags = :tags, notes = :notes WHERE id = :sessionId")
    suspend fun updateReflection(sessionId: Long, mood: Int?, tags: String, notes: String)

    @Query("DELETE FROM sleep_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM sleep_sessions")
    suspend fun clearAllSessions()

    // Audio clips (snore / sleep-talk)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioClip(clip: AudioClipEntity): Long

    @Query("SELECT * FROM audio_clips WHERE sessionId = :sessionId ORDER BY timestampMillis ASC")
    fun observeClipsForSession(sessionId: Long): Flow<List<AudioClipEntity>>

    @Query("SELECT * FROM audio_clips WHERE sessionId = :sessionId ORDER BY timestampMillis ASC")
    suspend fun getClipsForSession(sessionId: Long): List<AudioClipEntity>

    @Query("SELECT * FROM audio_clips WHERE timestampMillis < :cutoffMillis")
    suspend fun getClipsOlderThan(cutoffMillis: Long): List<AudioClipEntity>

    @Query("SELECT * FROM audio_clips")
    suspend fun getAllClips(): List<AudioClipEntity>

    @Query("DELETE FROM audio_clips WHERE id = :clipId")
    suspend fun deleteClip(clipId: Long)

    @Query("DELETE FROM audio_clips WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteClipsOlderThan(cutoffMillis: Long)
}
