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

internal class Crc32 {
    private var crc: Int = INITIAL

    val value: Long
        get() {
            val inverted = crc.inv().toLong()
            return inverted and MASK
        }

    fun update(bytes: ByteArray) {
        var current = crc
        bytes.forEach { byte ->
            val mixed = current xor byte.toInt()
            val index = mixed and BYTE_MASK
            current = TABLE[index] xor (current ushr Byte.SIZE_BITS)
        }
        crc = current
    }

    private companion object {
        private const val INITIAL: Int = -1
        private const val MASK: Long = 0xffffffffL
        private const val BYTE_MASK: Int = 0xff
        private const val POLYNOMIAL: Int = -0x12477ce0
        private const val TABLE_SIZE: Int = 256
        private val TABLE: IntArray = IntArray(TABLE_SIZE) { index -> entryOf(index) }

        private fun entryOf(index: Int): Int {
            var entry = index
            repeat(Byte.SIZE_BITS) {
                val isOdd = entry and 1 == 1
                entry = entry ushr 1
                if (isOdd) entry = entry xor POLYNOMIAL
            }
            return entry
        }
    }
}
