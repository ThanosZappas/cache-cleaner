package com.cachecleaner.clean

import java.io.File

/**
 * Deletes targets and counts what was actually removed. Freed bytes are the sizes of files
 * whose delete() succeeded, so the total is measured, not guessed.
 */
class Deleter(
    private val onItemDone: () -> Unit = {},
    private val ensureActive: () -> Unit = {},
) {
    var freedBytes = 0L
        private set
    var files = 0
        private set
    var folders = 0
        private set
    var failed = 0
        private set

    /** Paths of deleted single files, for the media scanner on Android 10 and older. */
    val deletedFiles = mutableListOf<String>()

    fun delete(target: Target) {
        when (target) {
            is Target.FileItem -> {
                if (deleteFile(target.file)) deletedFiles += target.file.path
            }
            is Target.Contents -> deleteContents(target.dir)
            is Target.EmptyDir -> deleteEmptyDir(target.dir)
            Target.OtherAppCaches -> Unit // handled by CleanEngine through Shizuku
        }
    }

    private fun deleteFile(file: File): Boolean {
        ensureActive()
        val size = file.length()
        val ok = file.isFile && file.delete()
        when {
            ok -> {
                freedBytes += size
                files++
            }
            file.exists() -> failed++
            // Already gone since the scan: nothing freed, nothing failed.
        }
        onItemDone()
        return ok
    }

    private fun deleteContents(dir: File) {
        dir.walkBottomUp()
            .onEnter { !SharedStorageScanner.isSymlink(it) }
            .forEach { file ->
                when {
                    file == dir -> Unit
                    file.isFile -> if (file.name != SharedStorageScanner.NOMEDIA) deleteFile(file)
                    // Subfolders go too; delete() only succeeds if they ended up empty.
                    file.isDirectory -> file.delete()
                }
            }
    }

    private fun deleteEmptyDir(dir: File) {
        // Re-check: something may have been written since the scan. If so, keep it.
        if (dir.isDirectory && dir.list()?.isEmpty() == true) {
            if (dir.delete()) folders++ else failed++
        }
        onItemDone()
    }
}
