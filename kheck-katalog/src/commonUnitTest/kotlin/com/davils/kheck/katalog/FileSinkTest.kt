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

import com.davils.kheck.core.sink.custom.sink
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.CAPTURE
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.FILE
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.fixture.linesOf
import com.davils.kheck.katalog.fixture.log
import com.davils.kheck.katalog.fixture.namesIn
import com.davils.kheck.katalog.fixture.recorded
import com.davils.kheck.katalog.fixture.textOf
import com.davils.kheck.testing.CapturingSink
import com.davils.kore.core.size.DataSize
import com.davils.kore.kheck.info
import com.davils.kore.testing.HostileFragments
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.seconds

private const val APP: String = "app"
private const val WRITES: Int = 3
private const val FRESH: String = "fresh"

class FileSinkTest : FunSpec({
    context("writing") {
        test("appends every record as one line and creates the directory") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk, path = log("deep/below/app.log"))

                listOf("one", "two", "three").forEach { message -> logging.logger(APP).info { message } }
                logging.close()

                files.textOf(log("deep/below/app.log")) shouldBe """
                    |one
                    |two
                    |three
                    |
                """.trimMargin()
                files.namesIn(log("deep/below")) shouldContainExactly listOf("app.log", "app.log.lock")
            }
        }

        test("goes on with the log after a restart") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = fileLogging(files, disk)
                first.logger(APP).info { "before" }
                first.close()

                val second = fileLogging(files, disk)
                second.logger(APP).info { "after" }
                second.close()

                files.textOf(ACTIVE) shouldBe linesOf("before", "after")
            }
        }

        test("appends at most the write size at once") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) { maxWrite = DataSize(4L) }

                listOf("aaaa", "bbbb", "cccc").forEach { message -> logging.logger(APP).info { message } }
                logging.close()

                disk.faults.appends shouldBe WRITES
                files.textOf(ACTIVE) shouldBe """
                    |aaaa
                    |bbbb
                    |cccc
                    |
                """.trimMargin()
            }
        }

        test("writes hostile text as escaped lines, one per record") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk)

                HostileFragments.all.forEach { fragment -> logging.logger(APP).info { fragment } }
                logging.close()

                val text = files.textOf(ACTIVE)
                text.count { character -> character == '\n' } shouldBe HostileFragments.all.size
                text.none { character -> character == '\r' || character == '\u0000' || character == '\u001b' } shouldBe
                    true
            }
        }
    }

    context("durability") {
        test("makes each batch durable and then the flush of the logging") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk)

                logging.logger(APP).info { "durable" }
                logging.flush()

                disk.faults.flushes shouldBe 2
                logging.close()
            }
        }

        test("makes data durable only on a flush of the logging with OnClose") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) { durability = Durability.OnClose }

                logging.logger(APP).info { "volatile" }
                logging.flush()

                disk.faults.flushes shouldBe 1
                logging.close()
            }
        }

        test("makes data durable after the interval with Interval") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) { durability = Durability.Interval(2.seconds) }

                logging.logger(APP).info { "later" }
                logging.flush()
                val flushed = disk.faults.flushes
                logging.logger(APP).info { "timed" }
                logging.flush()
                delay(3.seconds)

                flushed shouldBe 1
                disk.faults.flushes shouldBeGreaterThan 1
                logging.close()
            }
        }
    }

    context("failures") {
        test("hands a batch the disk refuses to the fallback and recovers") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val fallback = CapturingSink()
                val logging = fileLogging(files, disk, extra = { sink(CAPTURE, fallback) { isExclusive = true } }) {
                    this.fallback = CAPTURE
                }

                disk.faults.isAppendFailing = true
                logging.logger(APP).info { "lost" }
                logging.flush()
                disk.faults.isAppendFailing = false
                logging.logger(APP).info { "kept" }
                logging.close()

                fallback.messages shouldBe listOf("lost")
                files.textOf(ACTIVE) shouldBe linesOf("kept")
                logging
                    .statistics()
                    .sinks
                    .getValue(FILE)
                    .failed shouldBe 1L
                logging.recorded.messages shouldContain "sink 'file' recovered"
            }
        }

        test("sets a log with a cut line aside before it writes again") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk)

                logging.logger(APP).info { "whole" }
                logging.flush()
                disk.faults.isAppendCut = true
                logging.logger(APP).info { "cut in two" }
                logging.flush()
                disk.faults.isAppendCut = false
                logging.logger(APP).info { FRESH }
                logging.close()

                files.textOf(ACTIVE) shouldBe linesOf(FRESH)
                files.namesIn() shouldContain "app.2026-11-10.1.log.gz"
                logging.recorded.messages.joinToString() shouldContain "it ends in a cut line"
            }
        }

        test("sets a cut line it finds on opening aside") {
            runTest {
                val disk = Disk()
                disk.memory.put(path = "app/app.log", text = "whole\nhal")
                val files = files(this, disk)
                val logging = fileLogging(files, disk)

                logging.logger(APP).info { FRESH }
                logging.close()

                files.textOf(ACTIVE) shouldBe linesOf(FRESH)
                files.namesIn() shouldContain "app.2026-11-10.1.log.gz"
            }
        }

        test("refuses a second writer of the same log") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = fileLogging(files, disk)
                first.logger(APP).info { "first" }
                first.flush()
                val fallback = CapturingSink()
                val second = fileLogging(files, disk, extra = { sink(CAPTURE, fallback) { isExclusive = true } }) {
                    this.fallback = CAPTURE
                    lockTimeout = 1.seconds
                }

                second.logger(APP).info { "second" }
                second.flush()
                first.close()
                second.close()

                fallback.messages shouldBe listOf("second")
                files.textOf(ACTIVE) shouldBe linesOf("first")
                second.recorded.messages.joinToString() shouldContain "sink 'file' failed"
            }
        }

        test("writes without a lock when told so") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) { lock = LockMode.None }

                logging.logger(APP).info { "unlocked" }
                logging.close()

                files.namesIn() shouldContainExactly listOf("app.log")
            }
        }
    }
})
