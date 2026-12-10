package com.yywspace.anethack

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

class AssetsLoader(val context: Context) {
    fun loadAssets(pathList:List<String>, overwrite:Boolean = false, onLoadFinished:((overwrite:Boolean)->Unit)? = null) {
        for (path in pathList) {
            if(File(context.filesDir, path).exists() && !overwrite)
                continue
            var curCnt = 0
            val maxCnt = countGameAssets(path)
            if (maxCnt <= 0) continue
            loadGameAssets(path) { _ ->
                curCnt += 1
                // Log.d("loadAssets", "$curCnt-$file")
            }
        }
        onLoadFinished?.invoke(overwrite)
    }

    /**
     * Keep bundled read-only data files (such as nethackdir/nhdat) in sync with
     * the APK assets across app upgrades without overwriting user data in nethackdir.
     */
    fun syncFiles(pathList: List<String>) {
        for (path in pathList) {
            val target = File(context.filesDir, path)
            syncFileIfChanged(target) { context.assets.open(path) }
        }
    }

    private fun loadGameAssets(path: String, onFileLoaded:((String)->Unit)? = null){
        val fileList = context.assets.list(path)
        val file = File(context.filesDir, path)
        if (fileList.isNullOrEmpty()) {
            FileOutputStream(file).use { fileOut ->
                context.assets.open(path).copyTo(fileOut)
            }
            onFileLoaded?.invoke(file.name)
        } else {
            if (!file.exists()) file.mkdirs()
            for (i in fileList.indices) {
                loadGameAssets(path + "/" + fileList[i], onFileLoaded)
            }
        }
    }

    private fun countGameAssets(path: String):Int{
        var fileCount = 0
        val fileList = context.assets.list(path)
        val file = File(context.filesDir, path)
        if (fileList.isNullOrEmpty()) {
            fileCount += 1
        } else {
            if (!file.exists()) file.mkdirs()
            for (i in fileList.indices)
                fileCount += countGameAssets(path + "/" + fileList[i])
        }
        return fileCount
    }

    companion object {
        internal fun syncFileIfChanged(
            target: File,
            openSource: () -> InputStream
        ): Boolean {
            if (target.isFile && openSource().use { src ->
                    FileInputStream(target).use { dst -> streamsEqual(src, dst) }
                }
            ) {
                return false
            }
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.tmp")
            try {
                openSource().use { src ->
                    FileOutputStream(tmp).use { out -> src.copyTo(out) }
                }
                if (!tmp.renameTo(target)) {
                    FileInputStream(tmp).use { src ->
                        FileOutputStream(target).use { out -> src.copyTo(out) }
                    }
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
            return true
        }

        internal fun streamsEqual(a: InputStream, b: InputStream): Boolean {
            val bufA = ByteArray(8192)
            val bufB = ByteArray(8192)
            while (true) {
                val readA = readChunk(a, bufA)
                val readB = readChunk(b, bufB)
                if (readA != readB) return false
                if (readA == 0) return true
                for (i in 0 until readA) {
                    if (bufA[i] != bufB[i]) return false
                }
            }
        }

        private fun readChunk(stream: InputStream, buf: ByteArray): Int {
            var total = 0
            while (total < buf.size) {
                val n = stream.read(buf, total, buf.size - total)
                if (n < 0) break
                total += n
            }
            return total
        }
    }
}