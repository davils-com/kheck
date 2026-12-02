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

import com.davils.katalog.core.FileEntry
import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.file.getOrThrow
import com.davils.kheck.katalog.retention.RetentionConfiguration
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlin.time.Clock

internal class Retention(
    private val fileSystem: FileSystem,
    private val naming: ArchiveNaming,
    private val configuration: RetentionConfiguration,
    private val clock: Clock,
    private val zone: TimeZone,
) {
    suspend fun applied() {
        val entries = fileSystem.list(naming.directory).getOrThrow()
        val archives = entries.mapNotNull { entry -> naming.parse(entry.name)?.let { name -> name to entry } }
        val newestFirst = archives.sortedByDescending { (name, _) -> name }
        var total = 0L
        newestFirst.forEachIndexed { position, (name, entry) ->
            total += entry.attributes.size
            if (!isKept(position = position, name = name, total = total)) removed(name, entry)
        }
    }

    private fun isKept(position: Int, name: ArchiveName, total: Long): Boolean {
        val isWithinCount = configuration.maxFiles?.let { maxFiles -> position < maxFiles } != false
        val age = clock.now() - name.date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone)
        val isWithinAge = configuration.maxAge?.let { maxAge -> age <= maxAge } != false
        val isWithinSize = configuration.maxTotalSize?.let { maxSize -> total <= maxSize.bytes } != false
        return isWithinCount && isWithinAge && isWithinSize
    }

    private suspend fun removed(name: ArchiveName, entry: FileEntry) {
        fileSystem.delete(entry.path).getOrThrow()
        fileSystem.delete(naming.chainOf(name.uncompressed))
    }
}
