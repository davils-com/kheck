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
import com.davils.kheck.core.Logging
import com.davils.kheck.core.lifecycle.logging
import com.davils.knot.shutdown.ShutdownPlanBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val DEFAULT_NAME: String = "logging"
private const val FILE_SYSTEM_SUFFIX: String = "-file-system-close"
private const val CLOSE_SUFFIX: String = "-close"

/**
 * Closes [logging] and then [fileSystem] as tasks of the shutdown, both in its last phase, `Flush`, so the records of
 * every earlier task are still written to the files of the logging before the file system closes.
 *
 * The tasks are `<name>-close`, as [logging] on the plan names it, and `<name>-file-system-close`, which runs after
 * it. Use it instead of closing the file system of the logs with `fileSystem(...)` of katalog, which closes in the
 * phase `Release` and so before the logging: the records of the shutdown would then be lost.
 *
 * @receiver the plan of the shutdown.
 * @param logging the logging to close.
 * @param fileSystem the file system its file sinks write to.
 * @param timeout the longest wait for the sinks, and for the file system to close.
 * @param name the name of the tasks without their suffixes; `logging` by default.
 * @since 2.0.0
 */
public fun ShutdownPlanBuilder<*>.fileLogging(
    logging: Logging,
    fileSystem: FileSystem,
    timeout: Duration = 5.seconds,
    name: String = DEFAULT_NAME,
) {
    logging(logging = logging, timeout = timeout, name = name)
    flush {
        task(name + FILE_SYSTEM_SUFFIX) {
            this.timeout = timeout
            after(name + CLOSE_SUFFIX)
            action { fileSystem.close() }
        }
    }
}
