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
import com.davils.katalog.directories.toHostPath
import com.davils.katalog.local.local
import com.davils.kheck.core.Logging
import com.davils.kheck.core.LoggingBuilder
import com.davils.kheck.core.format.plain.plain
import com.davils.kheck.core.integrity.IntegrityReport
import com.davils.kheck.core.logging
import com.davils.kheck.core.sink.custom.sink
import com.davils.kheck.katalog.fixture.CAPTURE
import com.davils.kheck.katalog.fixture.CRYPTO
import com.davils.kheck.katalog.fixture.LOGS
import com.davils.kheck.katalog.fixture.START
import com.davils.kheck.katalog.fixture.chainKey
import com.davils.kheck.katalog.fixture.log
import com.davils.kheck.testing.CapturingSink
import com.davils.kheck.testing.RecordingDiagnostics
import com.davils.kore.core.size.kibibytes
import com.davils.kore.kheck.info
import com.davils.kore.testing.TestClock
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPInputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.time.Duration.Companion.seconds

private const val LINE_LENGTH: Int = 599

@OptIn(ExperimentalPathApi::class)
class LocalFileSinkTest : FunSpec({
    test("rotates, compresses and seals a log on the local disk") {
        val directory = temporaryDirectory()
        try {
            onDisk { scope ->
                val files = localFiles(scope, directory)
                val logging = realLogging(scope, files) {
                    rotation {
                        maxSize = 1.kibibytes
                        zone = TimeZone.UTC
                    }
                    integrity { key = chainKey() }
                }
                val lines = listOf("a", "b").map { letter -> letter.repeat(LINE_LENGTH) }

                lines.forEach { line -> logging.logger("app").info { line } }
                logging.close()

                val folder = directory.resolve("app")
                val names = folder.listDirectoryEntries().map { entry -> entry.name }
                names.sorted() shouldContainExactly listOf(
                    "app.2026-11-10.1.log.chain",
                    "app.2026-11-10.1.log.gz",
                    "app.log",
                    "app.log.chain",
                    "app.log.lock",
                )
                inflated(folder.resolve("app.2026-11-10.1.log.gz")) shouldBe lines[0] + "\n"
                folder.resolve("app.log").readText() shouldBe lines[1] + "\n"
                val verification = files.verifyLog(log("app/app.2026-11-10.1.log.gz"), CRYPTO, chainKey())
                verification
                    .shouldBeInstanceOf<LogVerification.Verified>()
                    .report
                    .shouldBeInstanceOf<IntegrityReport.Intact>()
                files.close()
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    test("refuses a second writer through the lock of the operating system") {
        val directory = temporaryDirectory()
        try {
            onDisk { scope ->
                val files = localFiles(scope, directory)
                val first = realLogging(scope, files)
                first.logger("app").info { "first" }
                first.flush()
                val fallback = CapturingSink()
                val second = realLogging(scope, files, extra = { sink(CAPTURE, fallback) { isExclusive = true } }) {
                    this.fallback = CAPTURE
                    lockTimeout = 1.seconds
                }

                second.logger("app").info { "second" }
                second.flush()
                first.close()
                second.close()

                fallback.messages shouldBe listOf("second")
                directory.resolve("app/app.log").readText() shouldBe "first\n"
                files.close()
            }
        } finally {
            directory.deleteRecursively()
        }
    }
})

private fun temporaryDirectory(): Path = Files.createTempDirectory("kheck-katalog").toRealPath()

private fun onDisk(dispatcher: CoroutineDispatcher = Dispatchers.Default, block: suspend (CoroutineScope) -> Unit) {
    runBlocking {
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            block(scope)
        } finally {
            scope.cancel()
        }
    }
}

private fun realLogging(
    scope: CoroutineScope,
    files: FileSystem,
    extra: LoggingBuilder.() -> Unit = {},
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: FileSinkBuilder.() -> Unit = {},
): Logging = logging(scope, dispatcher) {
    clock = TestClock(START)
    diagnostics = RecordingDiagnostics()
    file(files, log("app/app.log")) {
        format = plain {
            zone = TimeZone.UTC
            layout { message() }
        }
        block()
    }
    extra()
}

private suspend fun localFiles(
    scope: CoroutineScope,
    directory: Path,
    io: CoroutineDispatcher = Dispatchers.IO,
): FileSystem = fileSystem(scope) {
    mount(LOGS) {
        local {
            root = directory.toHostPath()
            context = io
        }
    }
}

private fun inflated(file: Path): String = GZIPInputStream(Files.newInputStream(file)).use { input ->
    input.readBytes().decodeToString()
}
