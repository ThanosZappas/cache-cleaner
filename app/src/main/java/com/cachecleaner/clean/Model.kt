package com.cachecleaner.clean

import androidx.annotation.StringRes
import com.cachecleaner.R
import com.cachecleaner.shizuku.ShizukuState
import java.io.File

enum class Category(@StringRes val title: Int, @StringRes val description: Int) {
    APP_CACHE(R.string.cat_app_cache, R.string.cat_app_cache_desc),
    TEMP_FILES(R.string.cat_temp, R.string.cat_temp_desc),
    THUMBNAILS(R.string.cat_thumbnails, R.string.cat_thumbnails_desc),
    EMPTY_FOLDERS(R.string.cat_empty_folders, R.string.cat_empty_folders_desc),
    OLD_APKS(R.string.cat_apks, R.string.cat_apks_desc),
    LOG_FILES(R.string.cat_logs, R.string.cat_logs_desc);

    companion object {
        val defaults = setOf(APP_CACHE, TEMP_FILES, THUMBNAILS, LOG_FILES)

        /** Deleted only after the user confirms, so scheduled cleans skip them. */
        val needsConfirmation = setOf(EMPTY_FOLDERS, OLD_APKS)
    }
}

/** Something the cleaner will delete. */
sealed interface Target {
    /** A single file (temp file, log, APK). */
    data class FileItem(val file: File) : Target

    /** Everything inside [dir]; the folder itself and any .nomedia file stay. */
    data class Contents(val dir: File) : Target

    /** A folder that was empty when scanned; deleted only if it still is. */
    data class EmptyDir(val dir: File) : Target

    /** Every app's cache, trimmed by the system through Shizuku. */
    data object OtherAppCaches : Target
}

sealed interface Availability {
    data object Ready : Availability
    data object NeedsStorageAccess : Availability

    /** App caches when only this app's own cache can be cleaned, with the reason. */
    data class OwnCacheOnly(val shizuku: ShizukuState, val usageAccess: Boolean) : Availability
}

/** What a scan found for one category. [bytes] is always measured, never estimated. */
data class CategoryScan(
    val category: Category,
    val availability: Availability,
    val bytes: Long = 0,
    /** Files found, or folders for [Category.EMPTY_FOLDERS]. */
    val count: Int = 0,
    val targets: List<Target> = emptyList(),
) {
    val hasWork: Boolean get() = targets.isNotEmpty()
}

data class ScanResult(val categories: Map<Category, CategoryScan>, val finishedAt: Long) {
    operator fun get(category: Category): CategoryScan? = categories[category]

    fun selected(enabled: Set<Category>): List<CategoryScan> =
        categories.values.filter { it.category in enabled && it.hasWork }

    fun reclaimableBytes(enabled: Set<Category>): Long = selected(enabled).sumOf { it.bytes }
}

data class CleanResult(
    val freedBytes: Long,
    val filesDeleted: Int,
    val foldersDeleted: Int,
    /** Items that could not be deleted (in use, permission changed, ...). */
    val failed: Int,
)
