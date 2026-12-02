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
import com.davils.katalog.core.fileSystem
import com.davils.katalog.core.path.Path
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.LOGS
import com.davils.kheck.katalog.fixture.PlainDisk
import com.davils.kheck.katalog.fixture.chainKey
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.katalog.rotation.RotationConfiguration
import com.davils.kheck.testing.RecordingDiagnostics
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.mebibytes
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.validation.violation.ViolationCode
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private val BELOW_MIN: DataSize = DataSize(RotationConfiguration.MIN_SIZE.bytes - 1)

class FileSinkConfigurationTest : FunSpec({
    context("the path") {
        test("must name a file") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk, path = Path.root(LOGS)) shouldContainExactly listOf(FileSinkViolationCodes.NO_FILE)
            }
        }

        test("must lie in a mounted scheme") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk, path = Path.parse("elsewhere://app.log")) shouldContainExactly
                    listOf(FileSinkViolationCodes.NOT_MOUNTED)
            }
        }

        test("must lie in a mount that can append, move and lock") {
            runTest {
                val disk = Disk()
                val files = fileSystem(backgroundScope) {
                    timeSource = testScheduler.timeSource
                    mount(LOGS) { provider = PlainDisk(disk.memory) }
                }

                val failure = shouldThrow<ValidationException> { fileLogging(files, disk) }

                failure.report.errors
                    .single()
                    .code shouldBe FileSinkViolationCodes.UNSUPPORTED_MOUNT
                failure.message shouldContain "does not allow appending, moving, locking"
            }
        }

        test("must lie in a writable mount") {
            runTest {
                val disk = Disk()
                val files = files(this, disk) { isReadOnly = true }

                val failure = shouldThrow<ValidationException> { fileLogging(files, disk) }

                failure.message shouldContain "does not allow writing"
            }
        }

        test("must leave room for a rotation in the files of the mount") {
            runTest {
                val disk = Disk()
                val files = files(this, disk) { limits { maxFileSize = 8L * DataSize.MEBIBYTE } }

                codesOf(files, disk) shouldContainExactly listOf(FileSinkViolationCodes.FILE_SIZE_LIMIT)
            }
        }
    }

    context("the values") {
        test("refuse a level of gzip out of range") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk) { compression = LogCompression.Gzip(level = 0) } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_COMPRESSION)
                codesOf(files, disk) { compression = LogCompression.Gzip(level = 10) } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_COMPRESSION)
            }
        }

        test("refuse a lock timeout out of range") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk) { lockTimeout = Duration.ZERO } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_TIMEOUT)
                codesOf(files, disk) { lockTimeout = 2.hours } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_TIMEOUT)
            }
        }

        test("refuse an interval of durability out of range") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk) { durability = Durability.Interval(Duration.ZERO) } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_DURABILITY)
                codesOf(files, disk) { durability = Durability.Interval(2.hours) } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_DURABILITY)
            }
        }

        test("refuse sizes out of range") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk) { maxWrite = DataSize.ZERO } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_SIZE)
                codesOf(files, disk) { maxWrite = 65.mebibytes } shouldContainExactly
                    listOf(FileSinkViolationCodes.FILE_SIZE_LIMIT, FileSinkViolationCodes.INVALID_SIZE)
                codesOf(files, disk) { rotation { maxSize = BELOW_MIN } } shouldContainExactly
                    listOf(FileSinkViolationCodes.INVALID_SIZE)
            }
        }

        test("refuse a retention out of range") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)

                codesOf(files, disk) {
                    retention {
                        maxFiles = -1
                        maxAge = Duration.ZERO
                    }
                } shouldContainExactly List(size = 2) { FileSinkViolationCodes.INVALID_RETENTION }
            }
        }

        test("warn about a log that never rotates by size") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val builder = builderOf(files, disk)
                builder.rotation { maxSize = null }

                val report = builder.validate()

                report.warnings.map { violation -> violation.code } shouldContainExactly
                    listOf(FileSinkViolationCodes.UNBOUNDED_FILE)
            }
        }
    }

    context("the text") {
        test("shows the path and the settings and never the key") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                val builder = builderOf(files, disk)
                builder.integrity { key = chainKey() }
                builder.lockTimeout = 3.seconds

                val text = builder.build().toString()

                text shouldContain "path=logs://app/app.log"
                text shouldContain "lockTimeout=3s"
                text shouldContain "durability=EachBatch"
                text shouldNotContain "file-chain-key"
            }
        }
    }
})

private fun builderOf(files: FileSystem, disk: Disk): FileSinkBuilder =
    FileSinkBuilder(fileSystem = files, path = ACTIVE, clock = disk.clock, diagnostics = RecordingDiagnostics())

private fun TestScope.codesOf(
    files: FileSystem,
    disk: Disk,
    path: Path = ACTIVE,
    block: FileSinkBuilder.() -> Unit = {},
): List<ViolationCode> {
    val failure = shouldThrow<ValidationException> {
        fileLogging(
            files = files,
            disk = disk,
            path = path,
            block = block,
        )
    }
    return failure.report.errors.map { violation -> violation.code }
}
