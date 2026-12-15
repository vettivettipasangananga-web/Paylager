package com.pv.payledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.pv.payledger.ui.PayLedgerApp

class MainActivity : ComponentActivity() {
    private val viewModel: TransactionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PayLedgerApp(viewModel) }
    }
}
