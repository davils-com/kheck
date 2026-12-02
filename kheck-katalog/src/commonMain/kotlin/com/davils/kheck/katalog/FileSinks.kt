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
import com.davils.katalog.core.path.Path
import com.davils.kheck.core.LoggingBuilder
import com.davils.kheck.katalog.internal.FileSink

private const val DEFAULT_NAME: String = "file"

/**
 * Declares a sink that writes to the file [path] of the file system of katalog [fileSystem], such as
 * `file(fileSystem, Path.parse("logs://app.log")) { rotation { maxSize = 64.mebibytes } }`.
 *
 * The sink appends every batch to the log, rotates it into dated archives, compresses and deletes archives as
 * configured, locks the log against a second writer and, with `integrity { }`, stores the chain of every log next to
 * it as `<file>.chain`, going on from the last seal it stored across rotations and restarts. On a failure of the file
 * system the batch goes through the stages and to the fallback of the sink; a write that may have left a cut line or
 * a chain that no longer matches the log sets the log aside into an archive before the next one.
 *
 * kheck never touches storage outside [fileSystem], and never closes it: close the logging first and the file system
 * after it, such as with [fileLogging] on a shutdown of knot. The clock and the diagnostics of the sink are those the
 * logging has when the sink is declared.
 *
 * @receiver the logging being configured.
 * @param fileSystem the file system of katalog; it stays the application's.
 * @param path the active log, such as `logs://app.log`; its directory is created when missing.
 * @param name the name of the sink; `file` by default.
 * @param block configures the sink.
 * @since 2.0.0
 */
public fun LoggingBuilder.file(
    fileSystem: FileSystem,
    path: Path,
    name: String = DEFAULT_NAME,
    block: FileSinkBuilder.() -> Unit = {},
) {
    val builder = FileSinkBuilder(fileSystem = fileSystem, path = path, clock = clock, diagnostics = diagnostics)
    register(name = name, builder = builder, block = block, create = ::FileSink)
}
