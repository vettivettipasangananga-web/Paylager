package com.pv.payledger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val amountPaise: Long,
    val upiApp: String,
    val dateMillis: Long,
    val note: String,
    val verified: Boolean = false,
)
