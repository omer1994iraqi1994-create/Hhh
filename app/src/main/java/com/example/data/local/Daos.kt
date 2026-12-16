package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SignalReadingDao {
    @Query("SELECT * FROM signal_readings WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    fun observeReadingsSince(sinceTimestamp: Long): Flow<List<SignalReadingEntity>>

    @Query("SELECT * FROM signal_readings ORDER BY timestamp DESC LIMIT :limit")
    fun observeLatestReadings(limit: Int = 50): Flow<List<SignalReadingEntity>>

    @Query("SELECT * FROM signal_readings ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestReading(): SignalReadingEntity?

    @Query("SELECT * FROM signal_readings ORDER BY timestamp DESC")
    suspend fun getAllReadingsOnce(): List<SignalReadingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: SignalReadingEntity): Long

    @Query("DELETE FROM signal_readings")
    suspend fun clearAll()
}

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC LIMIT 30")
    fun observeRecentTests(): Flow<List<SpeedTestEntity>>

    @Query("SELECT * FROM speed_tests WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    fun observeTestsSince(sinceTimestamp: Long): Flow<List<SpeedTestEntity>>

    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC")
    suspend fun getAllTestsOnce(): List<SpeedTestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(test: SpeedTestEntity): Long

    @Query("DELETE FROM speed_tests")
    suspend fun clearAll()
}

@Dao
interface NetworkEventDao {
    @Query("SELECT * FROM network_events WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    fun observeEventsSince(sinceTimestamp: Long): Flow<List<NetworkEventEntity>>

    @Query("SELECT * FROM network_events ORDER BY timestamp DESC")
    suspend fun getAllEventsOnce(): List<NetworkEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: NetworkEventEntity): Long

    @Query("DELETE FROM network_events")
    suspend fun clearAll()
}

@Dao
interface SavedSpotDao {
    @Query("SELECT * FROM saved_spots ORDER BY dbm DESC, timestamp DESC")
    fun observeAllSpots(): Flow<List<SavedSpotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(spot: SavedSpotEntity): Long

    @Query("DELETE FROM saved_spots WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_spots")
    suspend fun clearAll()
}
