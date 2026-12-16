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

@file:OptIn(ExperimentalForeignApi::class)

package com.davils.kheck.katalog.internal.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.free
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.posix.memset
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.Z_STREAM_ERROR
import platform.zlib.deflate
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2
import platform.zlib.z_stream

internal class ZlibDeflation(level: Int) : Deflation {
    private val stream = nativeHeap.alloc<z_stream>()
    private val buffer = ByteArray(BUFFER)
    private val checksum = Crc32()
    private var size: Long = 0L
    private var isStarted: Boolean = false
    private var isOpen: Boolean = false

    init {
        memset(stream.ptr, 0, sizeOf<z_stream>().convert())
        val status = deflateInit2(
            strm = stream.ptr,
            level = level,
            method = Z_DEFLATED,
            windowBits = RAW_WINDOW_BITS,
            memLevel = MEMORY_LEVEL,
            strategy = Z_DEFAULT_STRATEGY,
        )
        isOpen = status == Z_OK
        if (!isOpen) nativeHeap.free(stream)
        check(isOpen) { "zlib could not start a deflation" }
    }

    override fun update(bytes: ByteArray): ByteArray {
        checksum.update(bytes)
        size += bytes.size
        val output = started()
        deflated(bytes, Z_NO_FLUSH, output)
        return joined(output)
    }

    override suspend fun finish(): ByteArray {
        val output = started()
        deflated(EMPTY, Z_FINISH, output)
        output += littleEndian(checksum.value)
        output += littleEndian(size)
        return joined(output)
    }

    override fun close() {
        if (!isOpen) return
        isOpen = false
        deflateEnd(stream.ptr)
        nativeHeap.free(stream)
    }

    private fun started(): MutableList<ByteArray> {
        val output = mutableListOf<ByteArray>()
        if (!isStarted) output += HEADER
        isStarted = true
        return output
    }

    private fun deflated(input: ByteArray, flush: Int, output: MutableList<ByteArray>) {
        check(isOpen) { "The deflation is closed" }
        val source = input.takeIf { bytes -> bytes.isNotEmpty() } ?: SINGLE
        source.usePinned { pinnedInput ->
            buffer.usePinned { pinnedOutput ->
                stream.next_in = pinnedInput.addressOf(0).reinterpret()
                stream.avail_in = input.size.convert()
                var isDone = false
                while (!isDone) {
                    stream.next_out = pinnedOutput.addressOf(0).reinterpret()
                    stream.avail_out = BUFFER.convert()
                    val status = deflate(stream.ptr, flush)
                    check(status != Z_STREAM_ERROR) { "zlib refused the deflation" }
                    val produced = BUFFER - stream.avail_out.toInt()
                    if (produced > 0) output += buffer.copyOf(produced)
                    isDone = isFinished(status, flush)
                }
            }
        }
    }

    private fun isFinished(status: Int, flush: Int): Boolean {
        val isFull = stream.avail_out.toInt() == 0
        val isFinishing = flush == Z_FINISH
        val isEnded = isFinishing && status == Z_STREAM_END
        val isDrained = !isFinishing && !isFull
        return isEnded || isDrained
    }

    private fun joined(parts: List<ByteArray>): ByteArray {
        val joined = ByteArray(parts.sumOf(ByteArray::size))
        var offset = 0
        parts.forEach { part ->
            part.copyInto(joined, offset)
            offset += part.size
        }
        return joined
    }

    private fun littleEndian(value: Long): ByteArray =
        ByteArray(INT_BYTES) { index -> (value shr index * Byte.SIZE_BITS).toByte() }

    private companion object {
        private const val BUFFER: Int = 64 * 1_024
        private const val INT_BYTES: Int = 4
        private const val RAW_WINDOW_BITS: Int = -15
        private const val MEMORY_LEVEL: Int = 8
        private val EMPTY: ByteArray = ByteArray(0)
        private val SINGLE: ByteArray = ByteArray(1)
        private val HEADER: ByteArray = byteArrayOf(0x1f, 0x8b.toByte(), 8, 0, 0, 0, 0, 0, 0, 0xff.toByte())
    }
}
