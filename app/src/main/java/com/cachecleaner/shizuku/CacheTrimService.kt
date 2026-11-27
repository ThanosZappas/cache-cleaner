package com.cachecleaner.shizuku

import kotlin.system.exitProcess

/**
 * Runs inside a process Shizuku starts as the shell (or root) user, not in the app.
 * Must keep a no-argument constructor; Shizuku creates it by class name.
 */
class CacheTrimService : ICacheTrimService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun trimCaches(): Int {
        // Asking the system to free far more space than exists clears every app's cache.
        // This is the same public shell command as `adb shell pm trim-caches`.
        val process = ProcessBuilder("pm", "trim-caches", "999999999999999")
            .redirectErrorStream(true)
            .start()
        process.inputStream.use { it.readBytes() }
        return process.waitFor()
    }
}
