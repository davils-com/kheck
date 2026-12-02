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

import com.davils.katalog.core.path.Path
import kotlinx.datetime.LocalDate

internal class ArchiveNaming(val active: Path) {
    private val fileName: String = checkNotNull(active.name) { "The log $active names no file" }

    private val suffix: String = active.extension?.let { extension -> ".$extension" }.orEmpty()

    private val base: String = fileName.removeSuffix(suffix)

    private val pattern: Regex = Regex(
        Regex.escape("$base.") +
            """(\d{4}-\d{2}-\d{2})\.([1-9]\d{0,8})""" +
            Regex.escape(suffix) +
            "(" +
            Regex.escape(GZIP) +
            ")?",
    )

    val directory: Path = checkNotNull(active.parent) { "The log $active has no directory" }

    val chain: Path = sibling(fileName + CHAIN)

    val lock: Path = sibling(fileName + LOCK)

    fun parse(name: String?): ArchiveName? {
        val match = name?.let(pattern::matchEntire) ?: return null
        val (date, index, gzip) = match.destructured
        val day = LocalDate.Formats.ISO.parseOrNull(date)
        return day?.let { found -> ArchiveName(date = found, index = index.toInt(), isCompressed = gzip.isNotEmpty()) }
    }

    fun parseChain(name: String?): ArchiveName? {
        val chainName = name?.takeIf { candidate -> candidate.endsWith(CHAIN) } ?: return null
        return parse(chainName.removeSuffix(CHAIN))?.takeUnless(ArchiveName::isCompressed)
    }

    fun archive(name: ArchiveName): Path = sibling(fileNameOf(name))

    fun chainOf(name: ArchiveName): Path = sibling(stem(name) + CHAIN)

    fun chainOf(log: Path): Path? {
        val name = log.name ?: return null
        return log.sibling(name.removeSuffix(GZIP) + CHAIN)
    }

    private fun fileNameOf(name: ArchiveName): String {
        val stem = stem(name)
        return when (name.isCompressed) {
            true -> stem + GZIP
            false -> stem
        }
    }

    private fun stem(name: ArchiveName): String = "$base.${name.date}.${name.index}$suffix"

    private fun sibling(name: String): Path = directory.child(name)

    companion object {
        const val GZIP: String = ".gz"
        const val CHAIN: String = ".chain"
        const val LOCK: String = ".lock"
    }
}
