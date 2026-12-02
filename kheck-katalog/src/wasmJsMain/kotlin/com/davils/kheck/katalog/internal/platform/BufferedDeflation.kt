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

internal class BufferedDeflation : Deflation {
    private val chunks = mutableListOf<ByteArray>()

    override fun update(bytes: ByteArray): ByteArray {
        chunks += bytes
        return EMPTY
    }

    override suspend fun finish(): ByteArray {
        val total = chunks.sumOf(ByteArray::size)
        val joined = ByteArray(total)
        var offset = 0
        chunks.forEach { chunk ->
            chunk.copyInto(joined, offset)
            offset += chunk.size
        }
        chunks.clear()
        return compressed(joined)
    }

    override fun close() {
        chunks.clear()
    }

    private companion object {
        private val EMPTY: ByteArray = ByteArray(0)
    }
}
