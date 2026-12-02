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
import com.davils.kheck.katalog.FileSinkBuilder
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.DIRECTORY
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.fixture.log
import com.davils.kheck.katalog.fixture.namesIn
import com.davils.kheck.katalog.internal.platform.Deflation
import com.davils.kheck.katalog.internal.platform.gzipDeflation
import com.davils.kheck.testing.RecordingDiagnostics
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

private val TENTH: LocalDate = LocalDate(year = 2026, month = 11, day = 10)
private val NAME: ArchiveName = ArchiveName(date = TENTH, index = 1, isCompressed = false)
private const val ARCHIVE: String = "app/app.2026-11-10.1.log"

class ArchivesTest : FunSpec({
    test("numbers the next archive after archives and chains of the same day") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            disk.memory.put(path = ARCHIVE, text = "a\n")
            disk.memory.put(path = "app/app.2026-11-10.4.log.chain", text = "")
            val diagnostics = RecordingDiagnostics()

            val next = archivesOf(files, disk, diagnostics).next(Instant.parse("2026-11-10T12:00:00Z"))

            next shouldBe ArchiveName(date = TENTH, index = 5, isCompressed = false)
        }
    }

    test("moves nothing that does not exist") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)

            archivesOf(files, disk, RecordingDiagnostics()).moved(source = ACTIVE, target = log("app/elsewhere.log"))

            disk.memory.exists("app/elsewhere.log") shouldBe false
        }
    }

    test("keeps an archive it cannot compress and reports it") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            disk.memory.put(path = ARCHIVE, text = "a\n")
            disk.memory.put(path = "$ARCHIVE.gz", text = "taken")
            val diagnostics = RecordingDiagnostics()

            archivesOf(files, disk, diagnostics).archived(NAME)

            diagnostics.messages.single() shouldContain "could not compress logs://app/app.2026-11-10.1.log"
            files.namesIn(DIRECTORY) shouldContainExactly listOf("app.2026-11-10.1.log", "app.2026-11-10.1.log.gz")
        }
    }

    test("reports once that the platform cannot compress") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            disk.memory.put(path = ARCHIVE, text = "a\n")
            val diagnostics = RecordingDiagnostics()
            val archives = archivesOf(files, disk, diagnostics) { null }

            archives.archived(NAME)
            archives.archived(NAME)

            diagnostics.messages shouldBe listOf(
                "file sink of logs://app/app.log cannot compress archives on this platform",
            )
        }
    }

    test("reports a retention that fails") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            disk.memory.put(path = ARCHIVE, text = "a\n")
            disk.faults.isListFailing = true
            val diagnostics = RecordingDiagnostics()

            archivesOf(files, disk, diagnostics).archived(NAME)

            diagnostics.messages.single() shouldContain "could not apply its retention"
        }
    }
})

private fun archivesOf(
    files: FileSystem,
    disk: Disk,
    diagnostics: RecordingDiagnostics,
    deflations: (Int) -> Deflation? = ::gzipDeflation,
): Archives {
    val builder = FileSinkBuilder(fileSystem = files, path = ACTIVE, clock = disk.clock, diagnostics = diagnostics)
    builder.rotation { zone = TimeZone.UTC }
    val configuration = builder.build()
    return Archives(
        configuration = configuration,
        naming = ArchiveNaming(ACTIVE),
        report = { message -> diagnostics.report("file sink of $ACTIVE $message") },
        deflations = deflations,
    )
}
