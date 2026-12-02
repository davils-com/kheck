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

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.append.Appender
import com.davils.katalog.core.append.FlushPolicy
import com.davils.katalog.core.appender
import com.davils.katalog.core.exists
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.lines
import com.davils.katalog.core.path.Path
import com.davils.kheck.core.integrity.ChainLines
import com.davils.kheck.core.integrity.IntegrityOptions
import com.davils.kheck.core.integrity.LogSeal
import kotlinx.coroutines.flow.takeWhile

internal class ChainStore(
    private val fileSystem: FileSystem,
    private val naming: ArchiveNaming,
    options: IntegrityOptions,
    private val policy: FlushPolicy,
) {
    val origin: LogSeal = LogSeal.origin(options.algorithm)
    val applicationAnchor: (suspend () -> LogSeal?)? = options.anchor
    private val macSize: Int = origin.mac.size
    private val pending = mutableListOf<String>()
    private var appender: Appender? = null
    private var isStarted: Boolean = false

    var last: LogSeal? = null
        private set

    suspend fun read(path: Path = naming.chain): StoredChain {
        if (!fileSystem.exists(path).getOrThrow()) return StoredChain.Missing
        val reading = ChainReading(macSize)
        val accepted = fileSystem.lines(path).takeWhile { line -> reading.accepted(line) }
        accepted.collect { }
        val attributes = fileSystem.stat(path).getOrThrow()
        return reading.result(attributes.size)
    }

    fun adopt(stored: StoredChain) {
        pending.clear()
        last = stored.last
        isStarted = stored is StoredChain.Valid
    }

    fun start(anchor: LogSeal?) {
        last = anchor
        isStarted = false
        pending.clear()
    }

    fun sealed(seal: LogSeal, text: String) {
        val previous = checkNotNull(last) { "The chain of ${naming.active} has no anchor" }
        check(seal.sequence == previous.sequence + 1) {
            "The chain of ${naming.active} ends at ${previous.sequence}, but the next line is ${seal.sequence}"
        }
        if (!isStarted && pending.isEmpty()) pending += ChainLines.anchor(previous)
        pending += ChainLines.format(seal, text)
        last = seal
    }

    suspend fun appended() {
        if (pending.isEmpty()) return
        val text = pending.joinToString(separator = LINE_BREAK, postfix = LINE_BREAK)
        val chain = opened()
        chain.appendText(text).getOrThrow()
        pending.clear()
        isStarted = true
    }

    suspend fun flush() {
        val chain = appender ?: return
        chain.flush().getOrThrow()
    }

    suspend fun close() {
        val current = appender ?: return
        appender = null
        current.close().getOrThrow()
    }

    suspend fun newestArchived(): LogSeal? {
        val entries = fileSystem.list(naming.directory).getOrThrow()
        val names = entries.mapNotNull { entry -> naming.parseChain(entry.name) }
        val newest = names.maxOrNull() ?: return null
        return read(naming.chainOf(newest)).last
    }

    private suspend fun opened(): Appender {
        appender?.let { current -> return current }
        val created = fileSystem.appender(naming.chain) { flush = policy }.getOrThrow()
        appender = created
        return created
    }

    private companion object {
        private const val LINE_BREAK: String = "\n"
    }
}
