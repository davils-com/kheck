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

package com.davils.kheck.katalog.fixture

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.file.getOrThrow
import com.davils.katalog.core.fileSystem
import com.davils.katalog.core.mount.MountBuilder
import com.davils.katalog.core.path.Path
import com.davils.katalog.core.path.Scheme
import com.davils.katalog.core.readBytes
import com.davils.kheck.core.Logging
import com.davils.kheck.core.LoggingBuilder
import com.davils.kheck.core.format.plain.plain
import com.davils.kheck.core.logging
import com.davils.kheck.katalog.FileSinkBuilder
import com.davils.kheck.katalog.file
import com.davils.kheck.katalog.internal.platform.gunzipped
import com.davils.kheck.testing.RecordingDiagnostics
import io.kotest.core.test.TestScope
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

val LOGS: Scheme = Scheme.of("logs")

val START: Instant = Instant.parse("2026-11-10T08:00:00Z")

val DIRECTORY: Path = log("app")

val ACTIVE: Path = log("app/app.log")

const val FILE: String = "file"

const val CAPTURE: String = "capture"

fun log(text: String): Path = Path.parse("logs://$text")

fun archive(name: String): Path = DIRECTORY.child(name)

fun linesOf(vararg lines: String): String = lines.joinToString(separator = LINE_BREAK, postfix = LINE_BREAK)

private const val LINE_BREAK: String = "\n"

suspend fun files(scope: TestScope, disk: Disk, block: MountBuilder.() -> Unit = {}): FileSystem =
    fileSystem(scope.backgroundScope) {
        timeSource = scope.testScheduler.timeSource
        mount(LOGS) {
            provider = disk.faults
            block()
        }
    }

fun TestScope.fileLogging(
    files: FileSystem,
    disk: Disk,
    path: Path = ACTIVE,
    extra: LoggingBuilder.() -> Unit = {},
    block: FileSinkBuilder.() -> Unit = {},
): Logging = logging(backgroundScope, StandardTestDispatcher(testScheduler)) {
    clock = disk.clock
    timeSource = testScheduler.timeSource
    diagnostics = RecordingDiagnostics()
    file(files, path) {
        format = plain {
            zone = TimeZone.UTC
            layout { message() }
        }
        block()
    }
    extra()
}

val Logging.recorded: RecordingDiagnostics
    get() = configuration.diagnostics as RecordingDiagnostics

suspend fun FileSystem.textOf(path: Path): String = bytesOf(path).decodeToString()

suspend fun FileSystem.inflatedOf(path: Path): String {
    val inflated = gunzipped(bytesOf(path), Long.MAX_VALUE)
    return checkNotNull(inflated).decodeToString()
}

suspend fun FileSystem.namesIn(directory: Path = DIRECTORY): List<String> {
    val entries = list(directory).getOrThrow()
    return entries.mapNotNull { entry -> entry.name }.sorted()
}

private suspend fun FileSystem.bytesOf(path: Path): ByteArray {
    val read = readBytes(path).getOrThrow()
    return read.toByteArray()
}
