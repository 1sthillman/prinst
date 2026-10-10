package com.mxw01.printpro.printer

import android.os.Build
import android.os.FileObserver
import android.util.Log
import java.io.File

class PrintQueueObserver(
    private val directoryPath: String,
    private val onNewFile: (filePath: String) -> Unit
) {

    companion object {
        private const val TAG = "PrintQueueObserver"
        private const val WATCH_MASK =
            FileObserver.CREATE or
            FileObserver.CLOSE_WRITE or
            FileObserver.MOVED_TO
    }

    private var observer: FileObserver? = null

    fun startWatching() {
        val dir = File(directoryPath)
        if (!dir.exists() || !dir.isDirectory) {
            Log.e(TAG, "Geçersiz dizin: $directoryPath")
            return
        }

        observer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            object : FileObserver(dir, WATCH_MASK) {
                override fun onEvent(event: Int, path: String?) {
                    handleEvent(event, path)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            object : FileObserver(directoryPath, WATCH_MASK) {
                override fun onEvent(event: Int, path: String?) {
                    handleEvent(event, path)
                }
            }
        }

        observer?.startWatching()
        Log.d(TAG, "Klasör izleme başladı: $directoryPath")
    }

    fun stopWatching() {
        observer?.stopWatching()
        observer = null
        Log.d(TAG, "Klasör izleme durdu: $directoryPath")
    }

    private fun handleEvent(event: Int, path: String?) {
        if (path == null) return

        val relevantEvent = when (event and FileObserver.ALL_EVENTS) {
            FileObserver.CLOSE_WRITE -> true
            FileObserver.MOVED_TO    -> true
            FileObserver.CREATE      -> false
            else                     -> false
        }

        if (!relevantEvent) return

        val fullPath = "$directoryPath/$path"
        val ext = path.substringAfterLast('.', "").lowercase()

        if (ext !in listOf("jpg", "jpeg", "png")) {
            Log.d(TAG, "Desteklenmeyen dosya: $path — atlanıyor")
            return
        }

        if (path.startsWith(".") || path.endsWith(".tmp")) {
            Log.d(TAG, "Geçici/gizli dosya atlandı: $path")
            return
        }

        Log.d(TAG, "Yazdırma kuyruğuna eklendi: $path (event: $event)")
        onNewFile(fullPath)
    }
}
