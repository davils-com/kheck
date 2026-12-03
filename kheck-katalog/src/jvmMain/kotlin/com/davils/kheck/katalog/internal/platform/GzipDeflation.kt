/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kheck.katalog.internal.platform

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater

internal class GzipDeflation(level: Int) : Deflation {
    private val deflater = Deflater(level, true)
    private val checksum = CRC32()
    private val buffer = ByteArray(BUFFER)
    private var size: Long = 0L
    private var isStarted: Boolean = false

    override fun update(bytes: ByteArray): ByteArray {
        checksum.update(bytes)
        size += bytes.size
        deflater.setInput(bytes)
        val output = started()
        drained(output) { deflater.needsInput() }
        return output.toByteArray()
    }

    override suspend fun finish(): ByteArray {
        val output = started()
        deflater.finish()
        drained(output) { deflater.finished() }
        output.writeBytes(littleEndian(checksum.value))
        output.writeBytes(littleEndian(size))
        return output.toByteArray()
    }

    override fun close() {
        deflater.end()
    }

    private fun started(): ByteArrayOutputStream {
        val output = ByteArrayOutputStream()
        if (!isStarted) output.write(HEADER)
        isStarted = true
        return output
    }

    private inline fun drained(output: ByteArrayOutputStream, isDone: () -> Boolean) {
        while (!isDone()) {
            val count = deflater.deflate(buffer)
            output.write(buffer, 0, count)
        }
    }

    private fun littleEndian(value: Long): ByteArray =
        ByteArray(INT_BYTES) { index -> (value shr index * Byte.SIZE_BITS).toByte() }

    private companion object {
        private const val BUFFER: Int = 64 * 1_024
        private const val INT_BYTES: Int = 4
        private val HEADER: ByteArray = byteArrayOf(0x1f, 0x8b.toByte(), 8, 0, 0, 0, 0, 0, 0, 0xff.toByte())
    }
}
