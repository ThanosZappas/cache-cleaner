package com.cachecleaner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cachecleaner.AppContainer
import com.cachecleaner.data.ThemeMode
import com.cachecleaner.schedule.ScheduleConfig
import com.cachecleaner.shizuku.ShizukuState
import com.cachecleaner.system.AccessStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Schedule and Settings. The settings values themselves come down from MainActivity. */
class PrefsViewModel(private val c: AppContainer) : ViewModel() {
    val access: StateFlow<AccessStatus> = c.access.status
    val shizuku: StateFlow<ShizukuState> = c.shizuku.state
    val nextRun: StateFlow<Long?> = c.scheduler.nextRun.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(mode: ThemeMode) = launch { c.settings.setTheme(mode) }

    fun setDynamicColor(on: Boolean) = launch { c.settings.setDynamicColor(on) }

    fun setNotify(on: Boolean) = launch { c.settings.setNotify(on) }

    fun updateSchedule(transform: (ScheduleConfig) -> ScheduleConfig) = launch {
        c.scheduler.apply(c.settings.updateSchedule(transform))
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
