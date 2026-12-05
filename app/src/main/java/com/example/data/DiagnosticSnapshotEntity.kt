package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_snapshots")
data class DiagnosticSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val bikeModelName: String,
    val ecuId: String,
    val rpm: Int?,
    val tpsPercent: Float?,
    val tpsVoltage: Float?,
    val ectCelsius: Int?,
    val batteryVoltage: Float?,
    val injectorMs: Float?,
    val dtcSummary: String,
    val rawHex: String,
)
