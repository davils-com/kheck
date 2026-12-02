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
import com.davils.kheck.katalog.fixture.LOGS
import com.davils.kheck.katalog.fixture.log
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeSorted
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.LocalDate

private val TENTH: LocalDate = LocalDate(year = 2026, month = 11, day = 10)
private val ELEVENTH: LocalDate = LocalDate(year = 2026, month = 11, day = 11)
private const val CHAIN_NAME: String = "app.2026-11-10.1.log.chain"
private const val ACTIVE_LOG: String = "app/app.log"

class ArchiveNamingTest : FunSpec({
    context("names") {
        test("names the archives, chains and lock of a log with an extension") {
            val naming = ArchiveNaming(log(ACTIVE_LOG))
            val name = ArchiveName(date = TENTH, index = 1, isCompressed = false)

            naming.archive(name) shouldBe log("app/app.2026-11-10.1.log")
            naming.archive(name.compressed) shouldBe log("app/app.2026-11-10.1.log.gz")
            naming.chainOf(name) shouldBe log("app/$CHAIN_NAME")
            naming.chain shouldBe log("app/app.log.chain")
            naming.lock shouldBe log("app/app.log.lock")
        }

        test("names the archives of a log without an extension") {
            val naming = ArchiveNaming(log("app/audit"))
            val name = ArchiveName(date = TENTH, index = 2, isCompressed = true)

            naming.archive(name) shouldBe log("app/audit.2026-11-10.2.gz")
            naming.parse("audit.2026-11-10.2.gz") shouldBe name
        }

        test("finds the chain of a log or an archive") {
            val naming = ArchiveNaming(log(ACTIVE_LOG))

            naming.chainOf(log("app/app.2026-11-10.1.log.gz")) shouldBe log("app/$CHAIN_NAME")
            naming.chainOf(Path.root(LOGS)).shouldBeNull()
        }

        test("refuses a root as the log") {
            shouldThrow<IllegalStateException> { ArchiveNaming(Path.root(LOGS)) }
        }
    }

    context("parsing") {
        test("reads only the names of its own archives") {
            val naming = ArchiveNaming(log(ACTIVE_LOG))

            naming.parse("app.2026-11-10.3.log") shouldBe ArchiveName(date = TENTH, index = 3, isCompressed = false)
            listOf(null, "app.log", "app.2026-11-10.0.log", "app.2026-13-40.1.log", "other.2026-11-10.1.log")
                .forEach { name -> naming.parse(name).shouldBeNull() }
        }

        test("reads only the chains of uncompressed archive names") {
            val naming = ArchiveNaming(log(ACTIVE_LOG))

            naming.parseChain(CHAIN_NAME) shouldBe ArchiveName(date = TENTH, index = 1, isCompressed = false)
            listOf(null, "app.log.chain", "app.2026-11-10.1.log.gz.chain", "app.2026-11-10.1.log")
                .forEach { name -> naming.parseChain(name).shouldBeNull() }
        }
    }

    context("archive names") {
        test("order by date and index and compare by value") {
            val first = ArchiveName(date = TENTH, index = 2, isCompressed = false)
            val second = ArchiveName(date = TENTH, index = 3, isCompressed = true)
            val third = ArchiveName(date = ELEVENTH, index = 1, isCompressed = false)

            listOf(first, second, third).shouldBeSorted()
            second.uncompressed shouldBe ArchiveName(date = TENTH, index = 3, isCompressed = false)
            first shouldNotBe first.compressed
            first shouldNotBe TENTH
            first.hashCode() shouldBe ArchiveName(date = TENTH, index = 2, isCompressed = false).hashCode()
            first.toString() shouldBe "ArchiveName(2026-11-10, 2, isCompressed=false)"
        }
    }
})
