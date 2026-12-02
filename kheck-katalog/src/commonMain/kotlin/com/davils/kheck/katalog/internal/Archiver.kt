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
import com.davils.katalog.core.file.WriteMode
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.path.Path
import com.davils.kheck.katalog.LogCompression
import com.davils.kheck.katalog.internal.platform.Deflation
import com.davils.kheck.katalog.internal.platform.gzipDeflation
import kotlinx.coroutines.flow.asFlow
import kotlinx.io.bytestring.ByteString

internal class Archiver(
    private val fileSystem: FileSystem,
    compression: LogCompression,
    private val deflations: (Int) -> Deflation? = ::gzipDeflation,
) {
    private val level: Int? = (compression as? LogCompression.Gzip)?.level

    val isCompressing: Boolean get() = level != null

    suspend fun compressed(source: Path, target: Path): Boolean {
        val deflation = level?.let(deflations) ?: return false
        val compressed = try {
            deflated(source, deflation)
        } finally {
            deflation.close()
        }
        fileSystem.write(path = target, chunks = compressed.asFlow(), mode = WriteMode.CreateNew).getOrThrow()
        fileSystem.delete(source).getOrThrow()
        return true
    }

    private suspend fun deflated(source: Path, deflation: Deflation): List<ByteString> {
        val chunks = mutableListOf<ByteString>()
        fileSystem.read(source).collect { chunk ->
            val bytes = chunk.getOrThrow().toByteArray()
            chunks += ByteString(deflation.update(bytes))
        }
        chunks += ByteString(deflation.finish())
        return chunks
    }
}
