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
import com.davils.katalog.core.append.FlushPolicy
import com.davils.katalog.core.file.FileAttributes
import com.davils.katalog.core.file.FileFailure
import com.davils.katalog.core.file.FileResult
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.path.Path
import com.davils.katalog.core.readBytes
import com.davils.kheck.core.integrity.LogSeal
import com.davils.kheck.katalog.Durability

private const val UNNAMED: String = "Throwable"
private const val LINE_BREAK: Byte = 10

internal suspend fun FileSystem.attributesOrNull(path: Path): FileAttributes? {
    val result = stat(path)
    val isMissing = result is FileResult.Failure && result.failure is FileFailure.NotFound
    return result.takeUnless { isMissing }?.getOrThrow()
}

internal suspend fun FileSystem.cutOf(path: Path, size: Long): String? {
    if (size == 0L) return null
    val last = readBytes(path = path, offset = size - 1, length = 1).getOrThrow()
    val lastByte = last.toByteArray().lastOrNull()
    return "it ends in a cut line".takeUnless { lastByte == LINE_BREAK }
}

internal fun problemOf(stored: StoredChain, size: Long, expected: LogSeal?): String? {
    val valid = stored as? StoredChain.Valid
    val problems = listOf(
        (stored as? StoredChain.Malformed)?.let { malformed -> "its chain ${malformed.reason}" },
        valid?.takeIf { chain -> chain.loggedBytes != size }?.let { chain ->
            "its chain covers ${chain.loggedBytes} of its $size bytes"
        },
        "it has no chain".takeIf { stored is StoredChain.Missing && size > 0L },
        "its chain does not end where the logging goes on".takeIf {
            expected != null && stored.last != null && stored.last != expected
        },
    )
    return problems.firstNotNullOfOrNull { problem -> problem }
}

internal fun FileResult<*>.orExisting() {
    val isExisting = this is FileResult.Failure && failure is FileFailure.AlreadyExists
    if (!isExisting) getOrThrow()
}

internal fun policyOf(durability: Durability): FlushPolicy = when (durability) {
    is Durability.Interval -> FlushPolicy.Every(durability.interval)
    Durability.EachBatch, Durability.OnClose -> FlushPolicy.OnClose
}

internal fun typeOf(failure: Throwable): String = failure::class.simpleName ?: UNNAMED
