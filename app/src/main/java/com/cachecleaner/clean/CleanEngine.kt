package com.cachecleaner.clean

import android.app.usage.StorageStatsManager
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import com.cachecleaner.shizuku.ShizukuManager
import com.cachecleaner.shizuku.ShizukuState
import com.cachecleaner.system.AccessChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** Scans and cleans. All file work runs on Dispatchers.IO; scans and cleans never overlap. */
class CleanEngine(
    private val context: Context,
    private val access: AccessChecker,
    private val shizuku: ShizukuManager,
) {
    private val mutex = Mutex()
    private val _lastScan = MutableStateFlow<ScanResult?>(null)
    val lastScan: StateFlow<ScanResult?> = _lastScan.asStateFlow()

    suspend fun scan(): ScanResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val active = coroutineContext.job::ensureActive
            val categories = buildMap {
                put(Category.APP_CACHE, scanAppCaches())
                putAll(scanSharedStorage(active))
            }
            ScanResult(categories, System.currentTimeMillis())
        }.also { _lastScan.value = it }
    }

    suspend fun clean(
        scan: ScanResult,
        enabled: Set<Category>,
        onProgress: (Float) -> Unit = {},
    ): CleanResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val chosen = scan.selected(enabled)
            val trimOthers = chosen.any { Target.OtherAppCaches in it.targets }

            // Progress counts files and folders; the Shizuku trim counts as a quarter extra.
            val units = chosen.sumOf { it.count }.coerceAtLeast(1)
            val total = (units + if (trimOthers) (units / 4).coerceAtLeast(1) else 0).toFloat()
            var done = 0
            var lastPercent = -1
            val deleter = Deleter(
                onItemDone = {
                    done++
                    val percent = (done * 100 / total).toInt()
                    if (percent != lastPercent) {
                        lastPercent = percent
                        onProgress((done / total).coerceAtMost(1f))
                    }
                },
                ensureActive = coroutineContext.job::ensureActive,
            )

            // Measured before our own cache goes, so the system's drop includes it.
            val allAppsBefore = if (trimOthers) allAppsCacheBytes() else null
            var ownCacheFreed = 0L
            for (category in chosen) {
                val before = deleter.freedBytes
                category.targets.forEach(deleter::delete)
                if (category.category == Category.APP_CACHE) ownCacheFreed = deleter.freedBytes - before
            }

            var freed = deleter.freedBytes
            var failed = deleter.failed
            if (trimOthers) {
                if (!shizuku.trimAllCaches()) failed++
                val allAppsAfter = allAppsCacheBytes()
                if (allAppsBefore != null && allAppsAfter != null) {
                    // Swap our own count for the system-measured drop across all apps.
                    freed += max(allAppsBefore - allAppsAfter, ownCacheFreed) - ownCacheFreed
                }
            }
            onProgress(1f)

            // Android 10 and older don't update the media index on plain file deletes.
            if (Build.VERSION.SDK_INT < 30 && deleter.deletedFiles.isNotEmpty()) {
                MediaScannerConnection.scanFile(context, deleter.deletedFiles.toTypedArray(), null, null)
            }
            CleanResult(freed, deleter.files, deleter.folders, failed)
        }
    }

    private fun scanAppCaches(): CategoryScan {
        val ownDirs = listOfNotNull(context.cacheDir) + context.externalCacheDirs.filterNotNull()
        var ownBytes = 0L
        var ownCount = 0
        ownDirs.forEach { dir ->
            dir.walkTopDown().filter(File::isFile).forEach {
                ownBytes += it.length()
                ownCount++
            }
        }
        val ownTargets = if (ownCount > 0) ownDirs.map { Target.Contents(it) } else emptyList()

        val shizukuState = shizuku.refresh()
        val usageAccess = access.hasUsageAccess()
        val allApps = if (shizukuState == ShizukuState.Ready && usageAccess) allAppsCacheBytes() else null
        return if (allApps != null) {
            val others = if (allApps > 0) listOf(Target.OtherAppCaches) else emptyList()
            CategoryScan(Category.APP_CACHE, Availability.Ready, max(allApps, ownBytes), ownCount, ownTargets + others)
        } else {
            CategoryScan(
                Category.APP_CACHE,
                Availability.OwnCacheOnly(shizukuState, usageAccess),
                ownBytes, ownCount, ownTargets,
            )
        }
    }

    private fun scanSharedStorage(ensureActive: () -> Unit): Map<Category, CategoryScan> {
        val shared = Category.entries - Category.APP_CACHE
        if (!access.hasStorageAccess()) {
            return shared.associateWith { CategoryScan(it, Availability.NeedsStorageAccess) }
        }
        @Suppress("DEPRECATION") // still the primary shared-storage root with All files access
        val root = Environment.getExternalStorageDirectory()
        val apks = ApkInspector(context.packageManager)
        val found = SharedStorageScanner(root, apks::isObsolete, ensureActive).scan()
        return shared.associateWith { c ->
            CategoryScan(c, Availability.Ready, found.bytes[c] ?: 0, found.counts[c] ?: 0, found.targets[c].orEmpty())
        }
    }

    /** Cache of every app for this user, as the system measures it. Needs Usage access. */
    private fun allAppsCacheBytes(): Long? = runCatching {
        context.getSystemService(StorageStatsManager::class.java)
            .queryStatsForUser(StorageManager.UUID_DEFAULT, Process.myUserHandle())
            .cacheBytes
    }.getOrNull()
}
