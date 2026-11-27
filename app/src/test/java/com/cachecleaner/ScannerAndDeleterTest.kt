package com.cachecleaner

import com.cachecleaner.clean.Category
import com.cachecleaner.clean.Deleter
import com.cachecleaner.clean.SharedStorageScanner
import com.cachecleaner.clean.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScannerAndDeleterTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(path: String, bytes: Int = 10): File =
        File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(bytes)) }

    private fun dir(path: String): File = File(tmp.root, path).apply { mkdirs() }

    private fun scan(obsoleteApks: Set<String> = emptySet()) =
        SharedStorageScanner(tmp.root, { it.name in obsoleteApks }).scan()

    @Test fun classifiesEachFileOnce() {
        file("Download/a.tmp", 5)
        file("Documents/report.TEMP", 7)
        file("Logs/app.log", 3)
        file("Logs/app.log.2", 4)
        file("DCIM/.thumbnails/t1.jpg", 100)
        file("DCIM/.thumbnails/.nomedia", 0)
        file("SomeApp/cache/blob.bin", 50)
        file("SomeApp/cache/old.log", 9) // inside a cache folder: counted as temp, not log
        file("Download/old.apk", 1000)
        file("Download/new.apk", 2000)
        file("Music/song.mp3", 5000)

        val found = scan(obsoleteApks = setOf("old.apk"))

        assertEquals(5L + 7 + 50 + 9, found.bytes[Category.TEMP_FILES])
        assertEquals(3L + 4, found.bytes[Category.LOG_FILES])
        assertEquals(100L, found.bytes[Category.THUMBNAILS])
        assertEquals(1, found.counts[Category.THUMBNAILS]) // .nomedia not counted
        assertEquals(1000L, found.bytes[Category.OLD_APKS])
        assertEquals(null, found.targets[Category.EMPTY_FOLDERS])
    }

    @Test fun apksOnlyCountInDownload() {
        file("Documents/old.apk", 1000)
        assertEquals(null, scan(obsoleteApks = setOf("old.apk")).targets[Category.OLD_APKS])
    }

    @Test fun skipsAndroidFolder() {
        file("Android/media/x/file.tmp")
        dir("Android/media/empty")
        val found = scan()
        assertEquals(null, found.targets[Category.TEMP_FILES])
        assertEquals(null, found.targets[Category.EMPTY_FOLDERS])
    }

    @Test fun emptyFoldersBottomUpAndProtectedKept() {
        dir("Download")            // protected
        dir("DCIM/Camera")         // protected
        dir("Old/nested/deeper")   // removable chain
        file("Keep/.nomedia", 0)   // not empty: holds a file

        val targets = scan().targets[Category.EMPTY_FOLDERS].orEmpty().map { (it as Target.EmptyDir).dir }
        val names = targets.map { it.relativeTo(tmp.root).invariantSeparatorsPath }

        assertEquals(listOf("Old/nested/deeper", "Old/nested", "Old"), names)

        val deleter = Deleter()
        scan().targets[Category.EMPTY_FOLDERS]!!.forEach(deleter::delete)
        assertEquals(3, deleter.folders)
        assertFalse(File(tmp.root, "Old").exists())
        assertTrue(File(tmp.root, "Download").exists())
        assertTrue(File(tmp.root, "Keep/.nomedia").exists())
    }

    @Test fun contentsDeletionKeepsFolderAndNomedia() {
        file("App/cache/a.bin", 30)
        file("App/cache/sub/b.bin", 20)
        file("App/cache/.nomedia", 0)

        val deleter = Deleter()
        deleter.delete(Target.Contents(File(tmp.root, "App/cache")))

        assertEquals(50L, deleter.freedBytes)
        assertEquals(2, deleter.files)
        assertTrue(File(tmp.root, "App/cache").isDirectory)
        assertTrue(File(tmp.root, "App/cache/.nomedia").exists())
        assertFalse(File(tmp.root, "App/cache/sub").exists())
    }

    @Test fun emptyDirWithNewContentIsKept() {
        val d = dir("Later")
        val deleter = Deleter()
        file("Later/new.txt")
        deleter.delete(Target.EmptyDir(d))
        assertTrue(d.exists())
        assertEquals(0, deleter.folders)
        assertEquals(0, deleter.failed)
    }

    @Test fun missingFileIsNotAFailure() {
        val deleter = Deleter()
        deleter.delete(Target.FileItem(File(tmp.root, "gone.tmp")))
        assertEquals(0, deleter.failed)
        assertEquals(0L, deleter.freedBytes)
    }
}
