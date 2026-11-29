package com.etrisad.zenith.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.model.recap.RecapAvailability
import com.etrisad.zenith.data.model.recap.RecapRange
import com.etrisad.zenith.data.repository.RecapArchiveEntry
import com.etrisad.zenith.data.repository.RecapRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RecapUiState(
    val isLoading: Boolean = true,
    val availability: RecapAvailability? = null,
    val viewing: RecapRange? = null,
    val archive: List<RecapArchiveEntry> = emptyList(),
    val debugForceEnabled: Boolean = false
)

class RecapViewModel(
    context: Context,
    private val recapRepository: RecapRepository
) : ViewModel() {

    private val appContext = context.applicationContext
    private val _uiState = MutableStateFlow(RecapUiState())
    val uiState: StateFlow<RecapUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadedPeriod: RecapRange? = null

    init {
        refresh()
    }

    fun refresh() = load(force = false)

    private fun load(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val today = LocalDate.now()
            val availability = runCatching { recapRepository.recapFor(today, force = force) }
                .getOrElse { RecapAvailability.NotYet("once your usage has been tracked") }
            val archive = runCatching { recapRepository.archive(today) }
                .getOrDefault(_uiState.value.archive)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    availability = availability,
                    viewing = (availability as? RecapAvailability.Ready)?.stats?.range,
                    archive = archive,
                    debugForceEnabled = force
                )
            }
            loadedPeriod = (availability as? RecapAvailability.Ready)?.stats?.range
        }
    }

    fun openPeriod(range: RecapRange) {
        val current = _uiState.value.availability
        if (current is RecapAvailability.Ready && current.stats.range == range) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val stats = recapRepository.load(range)
            val today = LocalDate.now()
            val availability = RecapAvailability.Ready(stats, recapRepository.progressOf(range, today))
            _uiState.update { it.copy(isLoading = false, availability = availability, viewing = range) }
            loadedPeriod = range
        }
    }

    fun showCurrentPeriod() = load(force = false)

    fun setDebugForce(enabled: Boolean) {
        if (_uiState.value.debugForceEnabled == enabled) return
        _uiState.update { it.copy(debugForceEnabled = enabled) }
        load(force = enabled)
    }

    fun isViewingDuePeriod(): Boolean {
        val state = _uiState.value
        val shown = (state.availability as? RecapAvailability.Ready)?.stats?.range ?: return false
        return loadedPeriod == shown
    }
}

class RecapViewModelFactory(
    private val context: Context,
    private val recapRepository: RecapRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RecapViewModel::class.java)) {
            return RecapViewModel(context, recapRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
