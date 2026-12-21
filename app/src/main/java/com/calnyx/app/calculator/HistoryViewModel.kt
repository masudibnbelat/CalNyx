package com.calnyx.app.calculator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.calnyx.app.core.CalNyxApp
import com.calnyx.app.data.CalNyxRepository
import com.calnyx.app.data.HistoryEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    // Lazy: creating this ViewModel (the Normal calculator does,
    // for its history page) must not touch the database. The
    // repository and the flow are only built when the history
    // page is actually opened / cleared.
    private val repository: CalNyxRepository by lazy {
        val db = (application as CalNyxApp).database
        CalNyxRepository(db.worksheetDao(), db.historyDao())
    }

    val history: StateFlow<List<HistoryEntity>> by lazy {
        repository.getAllHistory()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }
}
