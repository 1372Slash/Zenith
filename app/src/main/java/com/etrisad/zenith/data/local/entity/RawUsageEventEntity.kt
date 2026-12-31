package com.etrisad.zenith.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "raw_usage_events",
    indices = [
        Index(value = ["timeStamp"]),
        Index(value = ["timeStamp", "eventType", "packageName"], unique = true)
    ]
)
data class RawUsageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val className: String? = null,
    val timeStamp: Long,
    val eventType: Int
)
