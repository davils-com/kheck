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

package com.davils.kheck.katalog

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.file.FileResult
import com.davils.katalog.core.path.Path
import com.davils.katalog.core.readBytes
import com.davils.kheck.core.integrity.IntegrityChain
import com.davils.kheck.katalog.internal.ArchiveNaming
import com.davils.kheck.katalog.internal.platform.gunzipped
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.mebibytes
import com.davils.krypt.core.algorithm.MacAlgorithm
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.primitive.key.SecretKey
import kotlinx.io.bytestring.ByteString

/**
 * The default limit of [verifyLog]: 256 MiB.
 *
 * @since 2.0.0
 */
public val DEFAULT_VERIFY_LIMIT: DataSize = 256.mebibytes

/**
 * Verifies the log at [path], which a file sink with `integrity { }` wrote, against the chain it stored next to it.
 *
 * [path] is the active log, such as `logs://app.log`, or an archive, such as `logs://app.2026-12-02.1.log.gz`; the
 * chain is the file of the same name without `.gz` and with `.chain`. A compressed archive is inflated first. The log
 * is read into memory, at most [maxSize] bytes before and after inflating, which bounds what a hostile archive can
 * cost. Every MAC is compared in constant time by [IntegrityChain.verify].
 *
 * Verify an archive, or the active log while its logging is closed or flushed: a log that is still being written
 * reports [com.davils.kheck.core.integrity.IntegrityReport.Incomplete] for the lines whose chain is not yet written.
 *
 * @receiver the file system of katalog.
 * @param path the log or the archive.
 * @param crypto the cryptography that computes the MACs.
 * @param key the key of the chain.
 * @param algorithm the algorithm of the chain; HMAC-SHA-256 by default, as a file sink writes it.
 * @param maxSize the most bytes of the log, before and after inflating; 256 MiB by default.
 * @return the report of the chain, [LogVerification.Unreadable] when the log or its chain cannot be read, or
 *   [LogVerification.Unchecked] when the log exceeds [maxSize] or cannot be inflated on this platform.
 * @since 2.0.0
 */
public suspend fun FileSystem.verifyLog(
    path: Path,
    crypto: Crypto,
    key: SecretKey,
    algorithm: MacAlgorithm = MacAlgorithm.HmacSha256,
    maxSize: DataSize = DEFAULT_VERIFY_LIMIT,
): LogVerification {
    val name = path.name.orEmpty()
    val chainPath = path.sibling(name.removeSuffix(ArchiveNaming.GZIP) + ArchiveNaming.CHAIN) ?: path
    val refusal = listOf(path, chainPath).firstNotNullOfOrNull { file -> refusalOf(file, maxSize) }
    if (refusal != null) return refusal
    val stored = storedOf(path = path, chainPath = chainPath, maxSize = maxSize)
    val verified = stored?.let { (log, chain) ->
        val report = IntegrityChain.verify(crypto = crypto, key = key, algorithm = algorithm, log = log, chain = chain)
        LogVerification.Verified(report)
    }
    return verified ?: LogVerification.Unchecked(path, maxSize.bytes)
}

private suspend fun FileSystem.refusalOf(file: Path, maxSize: DataSize): LogVerification? =
    when (val attributes = stat(file)) {
        is FileResult.Failure -> {
            LogVerification.Unreadable(file, attributes.failure)
        }

        is FileResult.Success -> {
            LogVerification.Unchecked(file, maxSize.bytes).takeIf {
                attributes.value.size > maxSize.bytes
            }
        }
    }

private suspend fun FileSystem.storedOf(
    path: Path,
    chainPath: Path,
    maxSize: DataSize,
): Pair<ByteString, List<String>>? {
    val raw = bytesOf(path)
    val chain = bytesOf(chainPath)?.decodeToString()
    val isCompressed = path.name?.endsWith(ArchiveNaming.GZIP) == true
    val log = when (isCompressed) {
        true -> raw?.let { bytes -> attempted { gunzipped(bytes, maxSize.bytes) }.getOrNull() }
        false -> raw
    }
    if (log == null || chain == null) return null
    val lines = chain.lines().filter(String::isNotEmpty)
    return ByteString(log) to lines
}

private suspend fun FileSystem.bytesOf(file: Path): ByteArray? {
    val read = readBytes(file) as? FileResult.Success ?: return null
    return read.value.toByteArray()
}
