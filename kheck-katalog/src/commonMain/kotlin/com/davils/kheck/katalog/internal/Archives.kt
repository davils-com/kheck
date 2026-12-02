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
import com.davils.katalog.core.exists
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.path.Path
import com.davils.kheck.katalog.FileSinkConfiguration
import com.davils.kheck.katalog.internal.platform.Deflation
import com.davils.kheck.katalog.internal.platform.gzipDeflation
import com.davils.kore.core.failure.attempted
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal class Archives(
    private val configuration: FileSinkConfiguration,
    private val naming: ArchiveNaming,
    private val report: (String) -> Unit,
    deflations: (Int) -> Deflation? = ::gzipDeflation,
) {
    private val fileSystem: FileSystem = configuration.fileSystem
    private val archiver = Archiver(fileSystem, configuration.compression, deflations)
    private val retention = Retention(
        fileSystem = fileSystem,
        naming = naming,
        configuration = configuration.retention,
        clock = configuration.clock,
        zone = configuration.rotation.zone,
    )
    private var isCompressionReported: Boolean = false

    suspend fun next(periodStart: Instant): ArchiveName {
        val date = periodStart.toLocalDateTime(configuration.rotation.zone).date
        val entries = fileSystem.list(naming.directory).getOrThrow()
        val names = entries.flatMap { entry -> listOfNotNull(naming.parse(entry.name), naming.parseChain(entry.name)) }
        val index = names.filter { name -> name.date == date }.maxOfOrNull(ArchiveName::index) ?: 0
        return ArchiveName(date = date, index = index + 1, isCompressed = false)
    }

    suspend fun moved(source: Path, target: Path) {
        if (!fileSystem.exists(source).getOrThrow()) return
        fileSystem.move(source = source, target = target).getOrThrow()
    }

    suspend fun recovered() {
        if (!archiver.isCompressing) return
        val entries = fileSystem.list(naming.directory).getOrThrow()
        val names = entries.mapNotNull { entry -> naming.parse(entry.name) }
        names.filterNot(ArchiveName::isCompressed).forEach { name ->
            fileSystem.delete(naming.archive(name.compressed))
            archived(name)
        }
    }

    suspend fun archived(name: ArchiveName) {
        compressed(name)
        val applied = attempted { retention.applied() }
        applied.exceptionOrNull()?.let { failure -> report("could not apply its retention: ${typeOf(failure)}") }
    }

    private suspend fun compressed(name: ArchiveName) {
        val source = naming.archive(name)
        val compression = attempted { archiver.compressed(source = source, target = naming.archive(name.compressed)) }
        compression.exceptionOrNull()?.let { failure ->
            report("could not compress $source, it stays uncompressed: ${typeOf(failure)}")
        }
        val isUncompressible = archiver.isCompressing && compression.getOrNull() == false
        if (isUncompressible && !isCompressionReported) report("cannot compress archives on this platform")
        isCompressionReported = isCompressionReported || isUncompressible
    }
}
