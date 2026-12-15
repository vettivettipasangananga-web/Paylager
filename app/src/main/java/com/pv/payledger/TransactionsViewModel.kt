package com.pv.payledger

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pv.payledger.data.PayLedgerDatabase
import com.pv.payledger.data.Transaction
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransactionsViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = PayLedgerDatabase.get(application).transactionDao()

    val transactions = dao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun save(transaction: Transaction) {
        viewModelScope.launch {
            if (transaction.id == 0L) dao.insert(transaction) else dao.update(transaction)
        }
    }

    fun delete(transaction: Transaction) {
        viewModelScope.launch { dao.delete(transaction) }
    }
}
