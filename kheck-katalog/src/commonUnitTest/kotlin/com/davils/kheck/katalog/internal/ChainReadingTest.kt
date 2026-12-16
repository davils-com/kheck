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

package com.davils.kheck.katalog.internal

import com.davils.katalog.core.file.FileFailure
import com.davils.katalog.core.file.FileResult
import com.davils.kheck.core.integrity.ChainLines
import com.davils.kheck.core.integrity.LogSeal
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString

private val ORIGIN: LogSeal = LogSeal.origin(MacAlgorithm.HmacSha256)
private val MAC_SIZE: Int = ORIGIN.mac.size
private const val SKIPPED: Long = 5L
private const val LOGGED: Long = 4L
private val ANCHOR: String = ChainLines.anchor(ORIGIN)
private val FIRST: String = ChainLines.format(LogSeal(sequence = 1L, mac = ORIGIN.mac), "one\n")

class ChainReadingTest : FunSpec({
    test("reads a chain that is whole") {
        val stored = read(listOf(ANCHOR, FIRST))

        val valid = stored.shouldBeInstanceOf<StoredChain.Valid>()
        valid.last.sequence shouldBe 1L
        valid.loggedBytes shouldBe LOGGED
    }

    test("reads an empty chain as missing") {
        read(emptyList()) shouldBe StoredChain.Missing
        StoredChain.Missing.last shouldBe null
    }

    test("names why a chain is malformed") {
        reasonOf(listOf("garbage")) shouldBe "line 1 is malformed"
        val wide = LogSeal(sequence = 0L, mac = ByteString(ByteArray(MAC_SIZE + MAC_SIZE)))
        reasonOf(listOf(ChainLines.anchor(wide))) shouldBe "line 1 is malformed"
        reasonOf(listOf(FIRST)) shouldBe "line 1 is no anchor"
        reasonOf(listOf(ANCHOR, ANCHOR)) shouldBe "line 2 seals no text"
        reasonOf(listOf(ANCHOR, ChainLines.format(LogSeal(sequence = SKIPPED, mac = ORIGIN.mac), "x\n"))) shouldBe
            "line 2 is out of order"
    }

    test("finds a chain that ends in a cut line") {
        val reading = ChainReading(MAC_SIZE)
        reading.accepted(FileResult.Success(ANCHOR)) shouldBe true

        val stored = reading.result(size = ANCHOR.length.toLong())

        stored.shouldBeInstanceOf<StoredChain.Malformed>().reason shouldBe "ends in a cut line"
        stored.last shouldBe null
    }

    test("names a chain that cannot be read") {
        val reading = ChainReading(MAC_SIZE)

        reading.accepted(FileResult.Failure(ACTIVE, FileFailure.NotFound)) shouldBe false

        reading.result(size = 0L).shouldBeInstanceOf<StoredChain.Malformed>().reason shouldBe "cannot be read: NotFound"
    }
})

private fun read(lines: List<String>): StoredChain {
    val reading = ChainReading(MAC_SIZE)
    lines.forEach { line -> reading.accepted(FileResult.Success(line)) }
    val size = lines.sumOf { line -> line.length + 1 }
    return reading.result(size.toLong())
}

private fun reasonOf(lines: List<String>): String {
    val reading = ChainReading(MAC_SIZE)
    for (line in lines) {
        if (!reading.accepted(FileResult.Success(line))) break
    }
    val stored = reading.result(size = 0L)
    return stored.shouldBeInstanceOf<StoredChain.Malformed>().reason
}
