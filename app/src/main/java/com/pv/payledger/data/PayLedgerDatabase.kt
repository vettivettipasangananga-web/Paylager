package com.pv.payledger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Transaction::class], version = 1, exportSchema = false)
abstract class PayLedgerDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var instance: PayLedgerDatabase? = null

        fun get(context: Context): PayLedgerDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                PayLedgerDatabase::class.java,
                "payledger.db",
            ).build().also { instance = it }
        }
    }
}
