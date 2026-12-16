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

package com.davils.kheck.katalog.rotation

import com.davils.kheck.katalog.LogCompression
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.archive
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.fixture.inflatedOf
import com.davils.kheck.katalog.fixture.linesOf
import com.davils.kheck.katalog.fixture.namesIn
import com.davils.kheck.katalog.fixture.textOf
import com.davils.kore.core.size.kibibytes
import com.davils.kore.kheck.info
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

private const val APP: String = "app"
private const val LINE_LENGTH: Int = 599
private const val FIRST: String = "app.2026-11-10.1.log.gz"
private const val SECOND: String = "app.2026-11-10.2.log.gz"
private const val ACTIVE_NAME: String = "app.log"
private const val LOCK: String = "app.log.lock"

class RotationTest : FunSpec({
    context("by size") {
        test("archives the log before a line that would make it too large") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) {
                    rotation {
                        maxSize = 1.kibibytes
                        zone = TimeZone.UTC
                    }
                }
                val lines = listOf("a", "b", "c").map { letter -> letter.repeat(LINE_LENGTH) }

                lines.forEach { line -> logging.logger(APP).info { line } }
                logging.close()

                files.namesIn() shouldContainExactly listOf(
                    FIRST,
                    SECOND,
                    ACTIVE_NAME,
                    LOCK,
                )
                files.inflatedOf(archive(FIRST)) shouldBe linesOf(lines[0])
                files.inflatedOf(archive(SECOND)) shouldBe linesOf(lines[1])
                files.textOf(ACTIVE) shouldBe linesOf(lines[2])
            }
        }

        test("keeps archives uncompressed without a compression") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) {
                    compression = LogCompression.None
                    rotation {
                        maxSize = 1.kibibytes
                        zone = TimeZone.UTC
                    }
                }

                listOf("a", "b").forEach { letter -> logging.logger(APP).info { letter.repeat(LINE_LENGTH) } }
                logging.close()

                files.namesIn() shouldContainExactly listOf("app.2026-11-10.1.log", ACTIVE_NAME, LOCK)
            }
        }
    }

    context("by time") {
        test("archives the log of a day under the date it started") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) { rotation { zone = TimeZone.UTC } }

                logging.logger(APP).info { "monday" }
                logging.flush()
                disk.clock.advanceBy(1.days)
                logging.logger(APP).info { "tuesday" }
                logging.close()

                files.inflatedOf(archive(FIRST)) shouldBe linesOf("monday")
                files.textOf(ACTIVE) shouldBe linesOf("tuesday")
            }
        }

        test("archives the log of every hour") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) {
                    rotation {
                        interval = RotationInterval.Hourly
                        zone = TimeZone.UTC
                    }
                }

                listOf("eight", "nine", "ten").forEach { hour ->
                    logging.logger(APP).info { hour }
                    logging.flush()
                    disk.clock.advanceBy(1.hours)
                }
                logging.close()

                files.namesIn() shouldContainExactly listOf(FIRST, SECOND, ACTIVE_NAME, LOCK)
                files.inflatedOf(archive(SECOND)) shouldBe linesOf("nine")
            }
        }

        test("never rotates by time without an interval") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) {
                    rotation {
                        interval = null
                        zone = TimeZone.UTC
                    }
                }

                logging.logger(APP).info { "first" }
                logging.flush()
                disk.clock.advanceBy(2.days)
                logging.logger(APP).info { "second" }
                logging.close()

                files.textOf(ACTIVE) shouldBe linesOf("first", "second")
            }
        }
    }

    context("on start") {
        test("archives a log that is not empty when the sink opens") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val first = fileLogging(files, disk) { rotation { zone = TimeZone.UTC } }
                first.logger(APP).info { "earlier run" }
                first.close()

                val second = fileLogging(files, disk) {
                    rotation {
                        zone = TimeZone.UTC
                        isRotatedOnStart = true
                    }
                }
                second.logger(APP).info { "this run" }
                second.close()

                files.inflatedOf(archive(FIRST)) shouldBe linesOf("earlier run")
                files.textOf(ACTIVE) shouldBe linesOf("this run")
            }
        }

        test("never archives an empty log") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val logging = fileLogging(files, disk) {
                    rotation {
                        zone = TimeZone.UTC
                        isRotatedOnStart = true
                    }
                }
                logging.flush()
                disk.clock.advanceBy(2.days)
                logging.logger(APP).info { "only" }
                logging.close()

                files.namesIn() shouldContainExactly listOf(ACTIVE_NAME, LOCK)
            }
        }
    }

    context("recovery") {
        test("compresses an archive again that a crash left uncompressed") {
            runTest {
                val disk = Disk()
                disk.memory.put(path = "app/app.2026-11-10.1.log", text = "left behind\n")
                disk.memory.put(path = "app/$FIRST", text = "partial")
                val files = files(this, disk)
                val logging = fileLogging(files, disk) { rotation { zone = TimeZone.UTC } }

                logging.flush()
                logging.close()

                files.namesIn() shouldContainExactly listOf(FIRST, LOCK)
                files.inflatedOf(archive(FIRST)) shouldBe linesOf("left behind")
            }
        }
    }
})
