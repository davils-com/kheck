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
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.posix.memset
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2
import platform.zlib.inflateReset
import platform.zlib.z_stream

internal object ZlibInflation {
    private const val BUFFER: Int = 64 * 1_024
    private const val GZIP_WINDOW_BITS: Int = 31

    fun inflated(bytes: ByteArray, maxSize: Long): ByteArray = memScoped {
        require(bytes.isNotEmpty()) { "The archive is empty" }
        val stream = alloc<z_stream>()
        memset(stream.ptr, 0, sizeOf<z_stream>().convert())
        check(inflateInit2(stream.ptr, GZIP_WINDOW_BITS) == Z_OK) { "zlib could not start an inflation" }
        try {
            members(stream, bytes, maxSize)
        } finally {
            inflateEnd(stream.ptr)
        }
    }

    private fun members(stream: z_stream, bytes: ByteArray, maxSize: Long): ByteArray {
        val output = mutableListOf<ByteArray>()
        var total = 0L
        val buffer = ByteArray(BUFFER)
        bytes.usePinned { pinnedInput ->
            buffer.usePinned { pinnedOutput ->
                stream.next_in = pinnedInput.addressOf(0).reinterpret()
                stream.avail_in = bytes.size.convert()
                var isDone = false
                while (!isDone) {
                    stream.next_out = pinnedOutput.addressOf(0).reinterpret()
                    stream.avail_out = BUFFER.convert()
                    val status = inflate(stream.ptr, Z_NO_FLUSH)
                    val produced = BUFFER - stream.avail_out.toInt()
                    val isProgress = produced > 0 || status == Z_STREAM_END
                    require(status == Z_OK || status == Z_STREAM_END) { "The archive is not a valid gzip stream" }
                    require(isProgress || stream.avail_in.toInt() > 0) { "The archive ends inside a gzip stream" }
                    total += produced
                    require(total <= maxSize) { "The archive inflates to more than $maxSize bytes" }
                    if (produced > 0) output += buffer.copyOf(produced)
                    isDone = isFinished(stream, status)
                }
            }
        }
        return joined(output)
    }

    private fun isFinished(stream: z_stream, status: Int): Boolean {
        if (status != Z_STREAM_END) return false
        val hasMore = stream.avail_in.toInt() > 0
        if (hasMore) inflateReset(stream.ptr)
        return !hasMore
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
}
