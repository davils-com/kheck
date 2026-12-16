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

import com.davils.katalog.core.path.Path
import com.davils.kheck.core.integrity.IntegrityReport
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.CRYPTO
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.LOGS
import com.davils.kheck.katalog.fixture.archive
import com.davils.kheck.katalog.fixture.chainKey
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.fixture.linesOf
import com.davils.kheck.katalog.fixture.namesIn
import com.davils.kheck.katalog.fixture.recorded
import com.davils.kheck.katalog.fixture.textOf
import com.davils.kheck.katalog.internal.FileSink
import com.davils.kheck.testing.RecordingDiagnostics
import com.davils.kore.core.size.kibibytes
import com.davils.kore.kheck.info
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

private const val APP: String = "app"
private const val FAILED: String = "sink 'file' failed"
private const val LONG_LINE: Int = 599
private const val CORRUPT: String = "app.2026-11-10.1.log.gz"

class FileSinkEdgesTest : FunSpec({
    test("keeps no anchor without an integrity chain") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val builder = FileSinkBuilder(
                fileSystem = files,
                path = ACTIVE,
                clock = disk.clock,
                diagnostics = RecordingDiagnostics(),
            )

            val sink = FileSink(builder.build())

            sink.anchor().shouldBeNull()
        }
    }

    test("starts a chain it could not open with at the origin and sets the stored chain aside") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val first = fileLogging(files, disk) { integrity { key = chainKey() } }
            first.logger(APP).info { "first" }
            first.flush()
            val second = fileLogging(files, disk) {
                integrity { key = chainKey() }
                lockTimeout = 1.seconds
            }
            second.flush()
            first.close()

            second.logger(APP).info { "second" }
            second.close()

            val verification = files.verifyLog(path = ACTIVE, crypto = CRYPTO, key = chainKey())
            val report = verification.shouldBeInstanceOf<LogVerification.Verified>().report
            report.shouldBeInstanceOf<IntegrityReport.Intact>().anchor.sequence shouldBe 0L
            files.namesIn() shouldContain "app.2026-11-10.1.log.chain"
        }
    }

    test("chains from the origin when the anchor of the application fails") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk) {
                integrity {
                    key = chainKey()
                    anchor { error("unreadable") }
                }
            }

            logging.logger(APP).info { "first" }
            logging.close()

            logging.recorded.messages.joinToString() shouldContain "chains from the origin, its anchor failed"
        }
    }

    test("reports a flush that fails and writes on") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk) { durability = Durability.OnClose }

            logging.logger(APP).info { "kept" }
            disk.faults.isFlushFailing = true
            logging.flush()
            disk.faults.isFlushFailing = false
            logging.logger(APP).info { "also kept" }
            logging.close()

            logging.recorded.messages.joinToString() shouldContain FAILED
            files.textOf(ACTIVE) shouldBe linesOf("kept", "also kept")
        }
    }

    test("reports a close that fails") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk)

            logging.logger(APP).info { "last" }
            logging.flush()
            disk.faults.isCloseFailing = true
            logging.close()

            logging.recorded.messages.joinToString() shouldContain FAILED
        }
    }

    test("never rotates by size without a size") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk) { rotation { maxSize = null } }

            listOf("a", "b").forEach { letter -> logging.logger(APP).info { letter.repeat(LONG_LINE) } }
            logging.close()

            files.namesIn() shouldContainExactly listOf("app.log", "app.log.lock")
        }
    }

    test("rotates by size alone without an interval") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk) {
                rotation {
                    interval = null
                    maxSize = 1.kibibytes
                    zone = TimeZone.UTC
                }
            }

            listOf("a", "b").forEach { letter -> logging.logger(APP).info { letter.repeat(LONG_LINE) } }
            logging.close()

            files.namesIn() shouldContain CORRUPT
        }
    }

    test("fails a batch when the log cannot be closed for a rotation") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk) { rotation { zone = TimeZone.UTC } }
            logging.logger(APP).info { "monday" }
            logging.flush()

            disk.faults.isCloseFailing = true
            disk.clock.advanceBy(1.days)
            logging.logger(APP).info { "tuesday" }
            logging.flush()
            disk.faults.isCloseFailing = false
            logging.close()

            logging.recorded.messages.joinToString() shouldContain FAILED
        }
    }

    test("leaves a root and a corrupt archive unchecked") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            disk.memory.put(path = "app/$CORRUPT", text = "not gzip")
            disk.memory.put(path = "app/app.2026-11-10.1.log.chain", text = "")

            val root = files.verifyLog(path = Path.root(LOGS), crypto = CRYPTO, key = chainKey())
            val corrupt = files.verifyLog(path = archive(CORRUPT), crypto = CRYPTO, key = chainKey())

            root.shouldBeInstanceOf<LogVerification.Unchecked>()
            corrupt.shouldBeInstanceOf<LogVerification.Unchecked>()
        }
    }
})
