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

package com.davils.kheck.katalog.retention

import com.davils.katalog.core.FileSystem
import com.davils.kheck.core.Logging
import com.davils.kheck.katalog.FileSinkBuilder
import com.davils.kheck.katalog.LogCompression
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.fixture.namesIn
import com.davils.kore.core.size.DataSize
import com.davils.kore.kheck.info
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days

private const val DAYS: Int = 4
private const val TOTAL_BYTES: Long = 6L
private const val TENTH: String = "app.2026-11-10.1.log"
private const val ELEVENTH: String = "app.2026-11-11.1.log"
private const val TWELFTH: String = "app.2026-11-12.1.log"
private const val THIRTEENTH: String = "app.2026-11-13.1.log"
private const val ACTIVE_NAME: String = "app.log"
private const val LOCK: String = "app.log.lock"
private const val NOTES: String = "notes.txt"

class RetentionTest : FunSpec({
    test("keeps the newest archives up to their count") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)

            rotatedDaily(this, files, disk) { retention { maxFiles = 2 } }

            files.namesIn() shouldContainExactly listOf(
                TWELFTH,
                THIRTEENTH,
                ACTIVE_NAME,
                LOCK,
                NOTES,
            )
        }
    }

    test("deletes archives older than their age") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)

            rotatedDaily(this, files, disk) { retention { maxAge = 2.days } }

            files.namesIn() shouldContainExactly listOf(
                TWELFTH,
                THIRTEENTH,
                ACTIVE_NAME,
                LOCK,
                NOTES,
            )
        }
    }

    test("keeps archives up to their total size") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)

            rotatedDaily(this, files, disk) { retention { maxTotalSize = DataSize(TOTAL_BYTES) } }

            files.namesIn() shouldContainExactly listOf(THIRTEENTH, ACTIVE_NAME, LOCK, NOTES)
        }
    }

    test("keeps every archive without limits") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)

            rotatedDaily(this, files, disk) {
                retention {
                    maxFiles = null
                    maxAge = null
                }
            }

            files.namesIn() shouldContainExactly listOf(
                TENTH,
                ELEVENTH,
                TWELFTH,
                THIRTEENTH,
                ACTIVE_NAME,
                LOCK,
                NOTES,
            )
        }
    }
})

private suspend fun rotatedDaily(scope: TestScope, files: FileSystem, disk: Disk, block: FileSinkBuilder.() -> Unit) {
    disk.memory.put(path = "app/$NOTES", text = "foreign")
    val logging: Logging = scope.fileLogging(files, disk) {
        compression = LogCompression.None
        rotation { zone = TimeZone.UTC }
        block()
    }
    repeat(DAYS + 1) { day ->
        logging.logger("app").info { "day$day" }
        logging.flush()
        disk.clock.advanceBy(1.days)
    }
    logging.close()
}
