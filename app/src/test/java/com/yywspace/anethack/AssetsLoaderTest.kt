package com.yywspace.anethack

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream

class AssetsLoaderTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun syncFileIfChanged_createsMissingFileAndParentDirs() {
        val target = File(tempFolder.root, "nethackdir/nhdat")
        val payload = "new-nhdat-content".toByteArray()

        val updated = AssetsLoader.syncFileIfChanged(target) { ByteArrayInputStream(payload) }

        assertTrue(updated)
        assertArrayEquals(payload, target.readBytes())
        assertFalse(File(target.parentFile, "${target.name}.tmp").exists())
    }

    @Test
    fun syncFileIfChanged_skipsIdenticalFileEvenWithPartialReads() {
        val payload = ByteArray(20000) { (it % 251).toByte() }
        val target = File(tempFolder.root, "nhdat").apply { writeBytes(payload) }

        val updated = AssetsLoader.syncFileIfChanged(target) {
            ChunkedInputStream(ByteArrayInputStream(payload), maxChunk = 17)
        }

        assertFalse(updated)
        assertArrayEquals(payload, target.readBytes())
    }

    @Test
    fun syncFileIfChanged_replacesStaleFileWithUpdatedContent() {
        val oldData = "old-broken-tou-strt".toByteArray()
        val newData = "fixed-tou-strt-content".toByteArray()
        val target = File(tempFolder.root, "nhdat").apply { writeBytes(oldData) }

        val updated = AssetsLoader.syncFileIfChanged(target) { ByteArrayInputStream(newData) }

        assertTrue(updated)
        assertArrayEquals(newData, target.readBytes())
        assertFalse(File(target.parentFile, "${target.name}.tmp").exists())
    }

    private class ChunkedInputStream(
        input: InputStream,
        private val maxChunk: Int
    ) : FilterInputStream(input) {
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            return super.read(b, off, minOf(len, maxChunk))
        }
    }
}
