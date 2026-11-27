package com.cachecleaner.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.cachecleaner.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

enum class ShizukuState { NotInstalled, NotRunning, Outdated, NeedsPermission, Denied, Ready }

/** Tracks whether Shizuku can be used and runs the cache trim through it. */
class ShizukuManager(private val context: Context) {
    private val _state = MutableStateFlow(ShizukuState.NotInstalled)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    fun start() {
        Shizuku.addBinderReceivedListenerSticky { refresh() }
        Shizuku.addBinderDeadListener { refresh() }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh() }
        refresh()
    }

    fun refresh(): ShizukuState = compute().also { _state.value = it }

    fun requestPermission() {
        if (refresh() == ShizukuState.NeedsPermission) {
            runCatching { Shizuku.requestPermission(REQUEST_CODE) }
        }
    }

    /** In a freshly started process the binder arrives shortly after launch. */
    suspend fun awaitBinder(timeoutMs: Long = 3_000) {
        if (refresh() != ShizukuState.NotRunning) return
        withTimeoutOrNull(timeoutMs) { state.first { it != ShizukuState.NotRunning } }
    }

    /** Clears every app's cache via `pm trim-caches` in a Shizuku user service. */
    suspend fun trimAllCaches(): Boolean {
        if (refresh() != ShizukuState.Ready) return false
        val args = Shizuku.UserServiceArgs(ComponentName(context, CacheTrimService::class.java))
            .daemon(false)
            .processNameSuffix("trim")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
        var connection: ServiceConnection? = null
        return try {
            val binder = withTimeoutOrNull(BIND_TIMEOUT_MS) {
                suspendCancellableCoroutine<IBinder> { cont ->
                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                            if (service != null && service.pingBinder() && cont.isActive) cont.resume(service)
                        }

                        override fun onServiceDisconnected(name: ComponentName?) = Unit
                    }
                    connection = conn
                    Shizuku.bindUserService(args, conn)
                }
            } ?: return false
            withContext(Dispatchers.IO) {
                ICacheTrimService.Stub.asInterface(binder).trimCaches() == 0
            }
        } catch (e: Exception) {
            false // binder died, Shizuku stopped, or permission revoked mid-way
        } finally {
            connection?.let { runCatching { Shizuku.unbindUserService(args, it, true) } }
        }
    }

    private fun compute(): ShizukuState = runCatching {
        when {
            !Shizuku.pingBinder() -> if (isInstalled()) ShizukuState.NotRunning else ShizukuState.NotInstalled
            Shizuku.isPreV11() -> ShizukuState.Outdated
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.Ready
            // In Shizuku's API this means "denied, don't ask again".
            Shizuku.shouldShowRequestPermissionRationale() -> ShizukuState.Denied
            else -> ShizukuState.NeedsPermission
        }
    }.getOrElse { if (isInstalled()) ShizukuState.NotRunning else ShizukuState.NotInstalled }

    private fun isInstalled(): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
    }.isSuccess

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE = 7
        private const val BIND_TIMEOUT_MS = 15_000L
    }
}
