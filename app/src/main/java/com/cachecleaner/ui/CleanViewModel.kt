package com.cachecleaner.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cachecleaner.AppContainer
import com.cachecleaner.clean.Category
import com.cachecleaner.clean.CleanResult
import com.cachecleaner.clean.ScanResult
import com.cachecleaner.clean.Target
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface Phase {
    data object Idle : Phase
    data class Cleaning(val progress: Float) : Phase
    data class Done(val result: CleanResult) : Phase
}

/** Shown before deleting APKs or empty folders. */
data class Confirmation(val apkNames: List<String>, val emptyFolders: Int)

data class CleanUiState(
    val scan: ScanResult? = null,
    val scanning: Boolean = false,
    val enabled: Set<Category> = Category.defaults,
    val phase: Phase = Phase.Idle,
    val confirmation: Confirmation? = null,
    val storageAccess: Boolean = true,
) {
    val reclaimableBytes: Long get() = scan?.reclaimableBytes(enabled) ?: 0L
    val emptyFolders: Int get() = scan?.selected(enabled)?.find { it.category == Category.EMPTY_FOLDERS }?.count ?: 0
    /** Only when something measurable would go: zero-byte leftovers alone don't count. */
    val canClean: Boolean
        get() = !scanning && phase !is Phase.Cleaning && (reclaimableBytes > 0 || emptyFolders > 0)
}

/** Shared by Home and Categories: both show the same scan. */
class CleanViewModel(private val c: AppContainer) : ViewModel() {
    private data class Local(
        val scanning: Boolean = false,
        val phase: Phase = Phase.Idle,
        val confirmation: Confirmation? = null,
    )

    private val local = MutableStateFlow(Local())
    private var scanJob: Job? = null
    private var scanGeneration = 0

    val state: StateFlow<CleanUiState> =
        combine(c.engine.lastScan, c.settings.settings, local, c.access.status) { scan, settings, l, access ->
            CleanUiState(scan, l.scanning, settings.enabled, l.phase, l.confirmation, access.storage)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, CleanUiState())

    init {
        // Rescan whenever what we may see or clean changes; the first emission starts the initial scan.
        combine(c.access.status, c.shizuku.state) { access, shizuku -> Triple(access.storage, access.usage, shizuku) }
            .distinctUntilChanged()
            .onEach { rescan() }
            .launchIn(viewModelScope)
    }

    fun onResume() {
        val last = c.engine.lastScan.value ?: return
        if (System.currentTimeMillis() - last.finishedAt > STALE_MS) rescan()
    }

    fun setEnabled(category: Category, on: Boolean) {
        viewModelScope.launch { c.settings.setCategoryEnabled(category, on) }
    }

    fun onCleanClick() {
        val s = state.value
        when (s.phase) {
            is Phase.Cleaning -> return
            is Phase.Done -> {
                local.update { it.copy(phase = Phase.Idle) }
                return
            }
            Phase.Idle -> Unit
        }
        val scan = s.scan?.takeIf { s.canClean } ?: return
        val apks = scan.selected(s.enabled)
            .find { it.category == Category.OLD_APKS }?.targets.orEmpty()
            .filterIsInstance<Target.FileItem>()
            .map { it.file.name }
        if (apks.isNotEmpty() || s.emptyFolders > 0) {
            local.update { it.copy(confirmation = Confirmation(apks, s.emptyFolders)) }
        } else {
            startClean(scan, s.enabled)
        }
    }

    fun confirmClean() {
        local.update { it.copy(confirmation = null) }
        val s = state.value
        s.scan?.let { startClean(it, s.enabled) }
    }

    fun dismissConfirmation() = local.update { it.copy(confirmation = null) }

    private fun rescan() {
        if (local.value.phase is Phase.Cleaning) return
        scanJob?.cancel()
        val generation = ++scanGeneration
        local.update { it.copy(scanning = true) }
        scanJob = viewModelScope.launch {
            try {
                c.engine.scan()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Scan failed", e) // keep showing the previous scan
            } finally {
                if (generation == scanGeneration) local.update { it.copy(scanning = false) }
            }
        }
    }

    private fun startClean(scan: ScanResult, enabled: Set<Category>) {
        scanJob?.cancel()
        local.update { it.copy(phase = Phase.Cleaning(0f), scanning = false) }
        viewModelScope.launch {
            val result = try {
                c.engine.clean(scan, enabled) { p -> local.update { it.copy(phase = Phase.Cleaning(p)) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Clean failed", e)
                CleanResult(freedBytes = 0, filesDeleted = 0, foldersDeleted = 0, failed = 1)
            }
            local.update { it.copy(phase = Phase.Done(result)) }
            rescan()
        }
    }

    private companion object {
        const val TAG = "CleanViewModel"
        const val STALE_MS = 2 * 60 * 1000L
    }
}
