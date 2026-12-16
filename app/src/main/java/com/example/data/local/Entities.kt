package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "signal_readings")
data class SignalReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val operatorName: String,
    val isAsiacell: Boolean,
    val networkGeneration: String,
    val networkTypeLabel: String,
    val dbm: Int?,
    val rsrp: Int?,
    val rsrq: Int?,
    val sinr: Int?,
    val rssi: Int?,
    val cellId: Long?,
    val pci: Int?,
    val tac: Int?,
    val earfcn: Int?,
    val qualityCode: String,
    val internetConnected: Boolean,
)

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Long,
    val jitterMs: Long,
    val networkType: String,
    val operatorName: String,
    val serverHost: String,
)

@Entity(tableName = "network_events")
data class NetworkEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val eventType: String, // WEAK_SIGNAL, SIGNAL_IMPROVED, INTERNET_LOST, INTERNET_RESTORED, OPTIMIZATION
    val title: String,
    val details: String,
    val dbm: Int?,
)

@Entity(tableName = "saved_spots")
data class SavedSpotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val label: String,
    val dbm: Int?,
    val rsrp: Int?,
    val networkType: String,
    val cellId: Long?,
    val qualityCode: String,
)
