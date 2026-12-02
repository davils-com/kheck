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

import com.davils.katalog.core.file.FileResult
import com.davils.kheck.core.integrity.ChainLine
import com.davils.kheck.core.integrity.ChainLines

internal class ChainReading(private val macSize: Int) {
    private var lines: Int = 0
    private var last: ChainLine? = null
    private var loggedBytes: Long = 0L
    private var textBytes: Long = 0L
    private var problem: String? = null

    fun accepted(result: FileResult<String>): Boolean = when (result) {
        is FileResult.Failure -> refused("cannot be read: ${result.failure::class.simpleName ?: UNNAMED}")
        is FileResult.Success -> acceptedLine(result.value)
    }

    fun result(size: Long): StoredChain {
        val reason = problem ?: CUT.takeIf { textBytes != size }
        val seal = last?.seal
        if (reason != null) return StoredChain.Malformed(reason)
        return seal?.let { found -> StoredChain.Valid(last = found, loggedBytes = loggedBytes) } ?: StoredChain.Missing
    }

    private fun acceptedLine(text: String): Boolean {
        val line = ChainLines.parse(text)
        problem = problemOf(line)
        val accepted = line?.takeIf { problem == null } ?: return false
        counted(accepted, text)
        return true
    }

    private fun refused(reason: String): Boolean {
        problem = reason
        return false
    }

    private fun counted(line: ChainLine, text: String) {
        lines++
        loggedBytes += line.length
        textBytes += text.encodeToByteArray().size + 1
        last = line
    }

    private fun problemOf(line: ChainLine?): String? {
        val previous = last
        val number = lines + 1
        val problems = listOf(
            "line $number is malformed".takeIf { line == null || line.seal.mac.size != macSize },
            "line 1 is no anchor".takeIf { previous == null && line != null && line.length != 0 },
            "line $number seals no text".takeIf { previous != null && line != null && line.length == 0 },
            "line $number is out of order".takeIf {
                previous != null && line != null && line.seal.sequence != previous.seal.sequence + 1
            },
        )
        return problems.firstNotNullOfOrNull { problem -> problem }
    }

    private companion object {
        private const val CUT: String = "ends in a cut line"
        private const val UNNAMED: String = "FileFailure"
    }
}
