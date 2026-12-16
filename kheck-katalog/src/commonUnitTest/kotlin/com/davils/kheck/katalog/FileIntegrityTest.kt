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
import com.davils.katalog.core.file.FileFailure
import com.davils.katalog.core.file.WriteMode
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.path.Path
import com.davils.katalog.core.writeText
import com.davils.kheck.core.Logging
import com.davils.kheck.core.LoggingBuilder
import com.davils.kheck.core.integrity.ChainLines
import com.davils.kheck.core.integrity.IntegrityReport
import com.davils.kheck.core.integrity.LogSeal
import com.davils.kheck.core.sink.custom.sink
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.CAPTURE
import com.davils.kheck.katalog.fixture.CRYPTO
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.chainKey
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.fixture.linesOf
import com.davils.kheck.katalog.fixture.log
import com.davils.kheck.katalog.fixture.namesIn
import com.davils.kheck.katalog.fixture.recorded
import com.davils.kheck.katalog.fixture.textOf
import com.davils.kheck.testing.CapturingSink
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.kibibytes
import com.davils.kore.kheck.info
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days

private const val APP: String = "app"
private const val ONE: String = "one"
private const val TWO: String = "two"
private const val THREE: String = "three"
private val FIRST_ARCHIVE: Path = log("app/app.2026-11-10.1.log.gz")
private val CHAIN: Path = log("app/app.log.chain")

class FileIntegrityTest : FunSpec({
    context("chains") {
        test("stores a chain that verifies the log") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = sealed(files, disk)

                listOf(ONE, TWO, THREE).forEach { message -> logging.logger(APP).info { message } }
                logging.close()

                files.verified(ACTIVE).shouldBeIntact(records = 3L, from = 0L)
                val chain = files.textOf(CHAIN).lines()
                chain.first() shouldBe ChainLines.anchor(LogSeal.origin(MacAlgorithm.HmacSha256))
            }
        }

        test("goes on from the last seal after a restart") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = sealed(files, disk)
                first.logger(APP).info { "before" }
                first.close()

                val second = sealed(files, disk)
                second.logger(APP).info { "after" }
                second.close()

                files.verified(ACTIVE).shouldBeIntact(records = 2L, from = 0L)
            }
        }

        test("carries the chain across a rotation into the next log") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = sealed(files, disk)

                logging.logger(APP).info { "monday" }
                logging.flush()
                disk.clock.advanceBy(1.days)
                logging.logger(APP).info { "tuesday" }
                logging.close()

                files.verified(FIRST_ARCHIVE).shouldBeIntact(records = 1L, from = 0L)
                files.verified(ACTIVE).shouldBeIntact(records = 1L, from = 1L)
                files.namesIn() shouldContain "app.2026-11-10.1.log.chain"
            }
        }

        test("anchors a new log at the newest archived chain") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = sealed(files, disk)
                first.logger(APP).info { "archived" }
                first.flush()
                disk.clock.advanceBy(1.days)
                first.logger(APP).info { "active" }
                first.close()
                files.delete(ACTIVE).getOrThrow()
                files.delete(CHAIN).getOrThrow()

                val second = sealed(files, disk)
                second.logger(APP).info { "fresh" }
                second.close()

                files.verified(ACTIVE).shouldBeIntact(records = 1L, from = 1L)
            }
        }

        test("starts at the anchor of the application in an empty directory") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val anchor = firstSealOf(this, files, disk)
                val logging = sealed(files, disk, path = log("other/app.log")) {
                    integrity {
                        key = chainKey()
                        anchor { anchor }
                    }
                }

                logging.logger(APP).info { "next" }
                logging.close()

                files.verified(log("other/app.log")).shouldBeIntact(records = 1L, from = anchor.sequence)
            }
        }
    }

    context("tampering") {
        test("shows a changed line") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = sealed(files, disk)
                listOf(ONE, TWO).forEach { message -> logging.logger(APP).info { message } }
                logging.close()

                files.writeText(path = ACTIVE, text = linesOf(ONE, "twO"), mode = WriteMode.Replace).getOrThrow()

                files.verified(ACTIVE) shouldBe LogVerification.Verified(IntegrityReport.Tampered(2L))
            }
        }

        test("sets a log aside whose chain does not match it") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = sealed(files, disk)
                first.logger(APP).info { ONE }
                first.close()
                files.writeText(path = ACTIVE, text = linesOf(ONE, "forged"), mode = WriteMode.Replace).getOrThrow()

                val second = sealed(files, disk)
                second.logger(APP).info { TWO }
                second.close()

                files.verified(FIRST_ARCHIVE) shouldBe LogVerification.Verified(IntegrityReport.Incomplete(1L))
                files.verified(ACTIVE).shouldBeIntact(records = 1L, from = 1L)
                second.recorded.messages.joinToString() shouldContain "its chain covers 4 of its 11 bytes"
            }
        }

        test("sets a log aside whose chain is malformed") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = sealed(files, disk)
                first.logger(APP).info { ONE }
                first.close()
                files.writeText(path = CHAIN, text = "garbage\n", mode = WriteMode.Append).getOrThrow()

                val second = sealed(files, disk)
                second.logger(APP).info { TWO }
                second.close()

                files.verified(ACTIVE).shouldBeIntact(records = 1L, from = 0L)
                second.recorded.messages.joinToString() shouldContain "its chain line 3 is malformed"
            }
        }

        test("starts a new log when the chain could not follow the log") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val fallback = CapturingSink()
                val logging = sealed(files, disk, extra = { sink(CAPTURE, fallback) { isExclusive = true } }) {
                    this.fallback = CAPTURE
                }
                logging.logger(APP).info { ONE }
                logging.flush()

                disk.faults.failingAppendsOf = ".chain"
                logging.logger(APP).info { TWO }
                logging.flush()
                disk.faults.failingAppendsOf = null
                logging.logger(APP).info { THREE }
                logging.close()

                fallback.messages shouldBe listOf(TWO)
                files.verified(FIRST_ARCHIVE) shouldBe LogVerification.Verified(IntegrityReport.Incomplete(1L))
                files.verified(ACTIVE).shouldBeIntact(records = 1L, from = 1L)
            }
        }

        test("starts a new log when a flush failed after the chain was written") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = sealed(files, disk)
                logging.logger(APP).info { ONE }
                logging.flush()

                disk.faults.isFlushFailing = true
                logging.logger(APP).info { TWO }
                logging.flush()
                disk.faults.isFlushFailing = false
                logging.logger(APP).info { THREE }
                logging.close()

                files.verified(ACTIVE).shouldBeIntact(records = 1L, from = 1L)
                logging.recorded.messages.joinToString() shouldContain "does not end where the logging goes on"
            }
        }
    }

    context("verification") {
        test("reports a missing chain as unreadable") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                disk.memory.put(path = "app/plain.log", text = "one\n")

                val verification = files.verifyLog(path = log("app/plain.log"), crypto = CRYPTO, key = chainKey())

                verification shouldBe LogVerification.Unreadable(log("app/plain.log.chain"), FileFailure.NotFound)
            }
        }

        test("leaves a log larger than the limit unchecked") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = sealed(files, disk)
                logging.logger(APP).info { "x".repeat(DataSize.KIBIBYTE.toInt()) }
                logging.close()

                val verification = files.verifyLog(
                    path = ACTIVE,
                    crypto = CRYPTO,
                    key = chainKey(),
                    maxSize = 1.kibibytes,
                )

                verification shouldBe LogVerification.Unchecked(ACTIVE, DataSize.KIBIBYTE)
                verification.toString() shouldBe "Unchecked(logs://app/app.log, maxSize=1024)"
            }
        }

        test("leaves an archive that inflates beyond the limit unchecked") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = sealed(files, disk)
                logging.logger(APP).info { "y".repeat(DataSize.KIBIBYTE.toInt() * 2) }
                logging.flush()
                disk.clock.advanceBy(1.days)
                logging.logger(APP).info { "z" }
                logging.close()

                val verification = files.verifyLog(
                    path = FIRST_ARCHIVE,
                    crypto = CRYPTO,
                    key = chainKey(),
                    maxSize = 1.kibibytes,
                )

                verification.shouldBeInstanceOf<LogVerification.Unchecked>()
            }
        }
    }
})

private fun TestScope.sealed(
    files: FileSystem,
    disk: Disk,
    path: Path = ACTIVE,
    extra: LoggingBuilder.() -> Unit = {},
    block: FileSinkBuilder.() -> Unit = {},
): Logging = fileLogging(files = files, disk = disk, path = path, extra = extra) {
    rotation { zone = TimeZone.UTC }
    integrity { key = chainKey() }
    block()
}

private suspend fun FileSystem.verified(path: Path): LogVerification =
    verifyLog(path = path, crypto = CRYPTO, key = chainKey())

private suspend fun firstSealOf(scope: TestScope, files: FileSystem, disk: Disk): LogSeal {
    val logging = scope.sealed(files, disk)
    logging.logger(APP).info { "seed" }
    logging.close()
    val line = ChainLines.parse(files.textOf(CHAIN).lines()[1])
    return checkNotNull(line).seal
}

private fun LogVerification.shouldBeIntact(records: Long, from: Long) {
    val verified = shouldBeInstanceOf<LogVerification.Verified>()
    val report = verified.report.shouldBeInstanceOf<IntegrityReport.Intact>()
    report.records shouldBe records
    report.anchor.sequence shouldBe from
}
