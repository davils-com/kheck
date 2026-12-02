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

import com.davils.katalog.core.append.Appender
import com.davils.katalog.core.append.FlushPolicy
import com.davils.katalog.core.appender
import com.davils.katalog.core.file.FileLock
import com.davils.katalog.core.file.WriteMode
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.writeText
import com.davils.kheck.core.integrity.LogSeal
import com.davils.kheck.core.sink.LogLine
import com.davils.kheck.core.sink.LogSink
import com.davils.kheck.katalog.Durability
import com.davils.kheck.katalog.FileSinkConfiguration
import com.davils.kheck.katalog.LockMode
import com.davils.kore.core.failure.attempted
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

internal class FileSink(private val configuration: FileSinkConfiguration) : LogSink {
    private val fileSystem = configuration.fileSystem
    private val path = configuration.path
    private val rotation = configuration.rotation
    private val naming = ArchiveNaming(path)
    private val schedule = rotation.interval?.let { interval -> RotationSchedule(interval, rotation.zone) }
    private val archives = Archives(configuration = configuration, naming = naming, report = ::report)
    private val policy: FlushPolicy = policyOf(configuration.durability)
    private val chain: ChainStore? = configuration.options.integrity?.let { options ->
        ChainStore(fileSystem = fileSystem, naming = naming, options = options, policy = policy)
    }
    private val pending = mutableListOf<ByteArray>()
    private var pendingBytes: Long = 0L
    private var log: Appender? = null
    private var lock: FileLock? = null
    private var size: Long = 0L
    private var periodStart: Instant = configuration.clock.now()
    private var boundary: Instant? = null
    private var isReady: Boolean = false
    private var expected: LogSeal? = null

    override suspend fun open() {
        ready()
        if (rotation.isRotatedOnStart && size > 0L) rotated(reason = null)
    }

    override suspend fun anchor(): LogSeal? {
        val store = chain ?: return null
        val seal = store.last ?: continuation(store)
        if (isReady && store.last == null) store.start(seal)
        expected = seal
        return seal
    }

    override suspend fun write(lines: List<LogLine>) {
        ready()
        isReady = false
        lines.forEach { line -> appended(line) }
        flushed()
        if (configuration.durability == Durability.EachBatch) durable()
        isReady = true
        expected = lines.last().seal ?: expected
    }

    override suspend fun flush() {
        if (!isReady) return
        isReady = false
        flushed()
        durable()
        isReady = true
    }

    override suspend fun close() {
        val flushing = attempted { flush() }.exceptionOrNull()
        val closing = closed()
        val releasing = lock?.let { held -> released(held) }
        lock = null
        isReady = false
        val failure = listOfNotNull(flushing, closing, releasing).firstOrNull()
        if (failure != null) throw failure
    }

    private suspend fun released(held: FileLock): Throwable? {
        val release = attempted { held.release() }
        return release.exceptionOrNull()
    }

    private suspend fun ready() {
        if (isReady) return
        damaged()
        closed()
        fileSystem.createDirectory(naming.directory).orExisting()
        owned()
        archives.recovered()
        inspected()
        boundary = schedule?.next(periodStart)
        isReady = true
    }

    private fun damaged() {
        isReady = false
        pending.clear()
        pendingBytes = 0L
    }

    private suspend fun appended(line: LogLine) {
        val bytes = line.text.encodeToByteArray()
        if (isRotationDue(bytes.size)) {
            flushed()
            rotated(reason = null)
        }
        pending += bytes
        pendingBytes += bytes.size
        line.seal?.let { seal -> chain?.sealed(seal = seal, text = line.text) }
        if (pendingBytes >= configuration.maxWrite.bytes) flushed()
    }

    private suspend fun flushed() {
        if (pending.isEmpty()) return
        val bytes = joined()
        pending.clear()
        pendingBytes = 0L
        val appender = opened()
        appender.append(ByteString(bytes)).getOrThrow()
        size += bytes.size
        chain?.appended()
    }

    private suspend fun durable() {
        val current = log
        if (current != null) current.flush().getOrThrow()
        chain?.flush()
    }

    private fun joined(): ByteArray {
        val bytes = ByteArray(pendingBytes.toInt())
        var offset = 0
        pending.forEach { record ->
            record.copyInto(bytes, offset)
            offset += record.size
        }
        return bytes
    }

    private fun isRotationDue(next: Int): Boolean {
        val written = size + pendingBytes
        val isDueByTime = boundary?.let { limit -> configuration.clock.now() >= limit } == true
        val isDueBySize = rotation.maxSize?.let { maxSize -> written + next > maxSize.bytes } == true
        return written > 0L && (isDueByTime || isDueBySize)
    }

    private suspend fun rotated(reason: String?, anchor: LogSeal? = chain?.last) {
        val failure = closed()
        if (reason == null && failure != null) throw failure
        val name = archives.next(periodStart)
        archives.moved(source = path, target = naming.archive(name))
        chain?.let { store ->
            archives.moved(source = naming.chain, target = naming.chainOf(name))
            store.start(anchor)
        }
        size = 0L
        startPeriod()
        reason?.let { why -> report("set its log aside as ${naming.archive(name)}, because $why") }
        archives.archived(name)
    }

    private fun startPeriod() {
        val now = configuration.clock.now()
        periodStart = now
        boundary = schedule?.next(now)
    }

    private suspend fun inspected() {
        val attributes = fileSystem.attributesOrNull(path)
        size = attributes?.size ?: 0L
        periodStart = attributes?.modifiedAt ?: configuration.clock.now()
        val stored = chain?.read() ?: StoredChain.Missing
        chain?.adopt(stored)
        val anchor = expected ?: stored.last
        val reason = fileSystem.cutOf(
            path,
            size,
        ) ?: chain?.let { problemOf(stored = stored, size = size, expected = expected) }
        if (reason != null) {
            rotated(reason = reason, anchor = anchor)
            return
        }
        if (chain?.last == null) chain?.start(expected)
    }

    private suspend fun owned() {
        val isHeld = lock?.isHeld == true
        if (configuration.lock == LockMode.None || isHeld) return
        fileSystem.writeText(path = naming.lock, text = "", mode = WriteMode.CreateNew).orExisting()
        lock = fileSystem.lock(path = naming.lock, isShared = false, timeout = configuration.lockTimeout).getOrThrow()
    }

    private suspend fun opened(): Appender {
        log?.let { current -> return current }
        val created = fileSystem.appender(path) { flush = policy }.getOrThrow()
        log = created
        return created
    }

    private suspend fun closed(): Throwable? {
        val current = log
        log = null
        val failures = listOfNotNull(
            current?.let { appender -> attempted { appender.close().getOrThrow() }.exceptionOrNull() },
            chain?.let { store -> attempted { store.close() }.exceptionOrNull() },
        )
        return failures.firstOrNull()
    }

    private suspend fun continuation(store: ChainStore): LogSeal {
        val archived = when (isReady) {
            true -> attempted { store.newestArchived() }.getOrNull()
            false -> null
        }
        return archived ?: applicationAnchor(store) ?: store.origin
    }

    private suspend fun applicationAnchor(store: ChainStore): LogSeal? {
        val anchor = store.applicationAnchor ?: return null
        val result = attempted { anchor() }
        result.exceptionOrNull()?.let { failure ->
            report("chains from the origin, its anchor failed: ${typeOf(failure)}")
        }
        return result.getOrNull()
    }

    private fun report(message: String) {
        configuration.diagnostics.report("file sink of $path $message")
    }
}
