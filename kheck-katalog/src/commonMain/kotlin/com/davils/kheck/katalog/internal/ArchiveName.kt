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

import kotlinx.datetime.LocalDate

internal class ArchiveName(val date: LocalDate, val index: Int, val isCompressed: Boolean) : Comparable<ArchiveName> {
    private val facts: List<Any> get() = listOf(date, index, isCompressed)

    val uncompressed: ArchiveName get() = ArchiveName(date = date, index = index, isCompressed = false)

    val compressed: ArchiveName get() = ArchiveName(date = date, index = index, isCompressed = true)

    override fun compareTo(other: ArchiveName): Int {
        val byDate = date.compareTo(other.date)
        return byDate.takeUnless { order -> order == 0 } ?: index.compareTo(other.index)
    }

    override fun equals(other: Any?): Boolean = other is ArchiveName && facts == other.facts

    override fun hashCode(): Int = facts.hashCode()

    override fun toString(): String = "ArchiveName($date, $index, isCompressed=$isCompressed)"
}
