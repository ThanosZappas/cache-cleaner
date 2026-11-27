package com.cachecleaner.clean

import java.io.File
import java.nio.file.Files
import java.util.EnumMap
import java.util.Locale

/**
 * One pass over shared storage that sorts junk into categories.
 * Every file lands in at most one category, so sizes never double-count.
 * Plain java.io so it can be unit-tested on the JVM.
 */
class SharedStorageScanner(
    private val root: File,
    private val isObsoleteApk: (File) -> Boolean,
    private val ensureActive: () -> Unit = {},
) {
    class Found {
        val targets = EnumMap<Category, MutableList<Target>>(Category::class.java)
        val bytes = EnumMap<Category, Long>(Category::class.java)
        val counts = EnumMap<Category, Int>(Category::class.java)

        fun add(category: Category, target: Target, size: Long, count: Int) {
            targets.getOrPut(category) { mutableListOf() } += target
            bytes[category] = (bytes[category] ?: 0L) + size
            counts[category] = (counts[category] ?: 0) + count
        }
    }

    fun scan(): Found = Found().also { walk(root, depth = 0, inDownloads = false, found = it) }

    /** Returns true when [dir] holds nothing but removable empty folders. */
    private fun walk(dir: File, depth: Int, inDownloads: Boolean, found: Found): Boolean {
        ensureActive()
        val children = dir.listFiles() ?: return false // unreadable: never treat as empty
        var empty = true
        for (child in children) {
            if (isSymlink(child)) {
                empty = false
                continue
            }
            if (!child.isDirectory) {
                empty = false
                classify(child, inDownloads, found)
                continue
            }
            val name = child.name.lowercase(Locale.ROOT)
            when {
                // Android/data and Android/obb are off-limits anyway; Android/media holds app media.
                depth == 0 && name == "android" -> empty = false
                name == ".thumbnails" -> {
                    empty = false
                    addContents(Category.THUMBNAILS, child, found)
                }
                name == "cache" || name == ".cache" -> {
                    empty = false
                    addContents(Category.TEMP_FILES, child, found)
                }
                else -> {
                    val childInDownloads = inDownloads || (depth == 0 && name == "download")
                    val childEmpty = walk(child, depth + 1, childInDownloads, found)
                    // Added after its children, so deleting in list order works bottom-up.
                    if (childEmpty && !isProtected(child)) {
                        found.add(Category.EMPTY_FOLDERS, Target.EmptyDir(child), 0, 1)
                    } else {
                        empty = false
                    }
                }
            }
        }
        return empty
    }

    private fun classify(file: File, inDownloads: Boolean, found: Found) {
        val name = file.name.lowercase(Locale.ROOT)
        val category = when {
            name == NOMEDIA -> return
            name.endsWith(".tmp") || name.endsWith(".temp") -> Category.TEMP_FILES
            LOG_NAME.matches(name) -> Category.LOG_FILES
            inDownloads && name.endsWith(".apk") && isObsoleteApk(file) -> Category.OLD_APKS
            else -> return
        }
        found.add(category, Target.FileItem(file), file.length(), 1)
    }

    private fun addContents(category: Category, dir: File, found: Found) {
        var bytes = 0L
        var count = 0
        dir.walkTopDown()
            .onEnter { !isSymlink(it) }
            .forEach { file ->
                if (file.isFile && file.name != NOMEDIA) {
                    bytes += file.length()
                    count++
                    if (count % 500 == 0) ensureActive()
                }
            }
        if (count > 0) found.add(category, Target.Contents(dir), bytes, count)
    }

    private fun isProtected(dir: File): Boolean =
        dir.relativeTo(root).invariantSeparatorsPath.lowercase(Locale.ROOT) in PROTECTED

    companion object {
        const val NOMEDIA = ".nomedia"
        private val LOG_NAME = Regex(""".+\.log(\.\d+)?""")

        /** Standard folders that apps and the system expect to exist, even when empty. */
        private val PROTECTED = setOf(
            "alarms", "audiobooks", "dcim", "documents", "download", "movies", "music",
            "notifications", "pictures", "podcasts", "recordings", "ringtones", "screenshots",
            "dcim/camera", "dcim/screenshots", "pictures/screenshots",
        )

        fun isSymlink(file: File): Boolean =
            runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(true)
    }
}
