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

import com.davils.katalog.core.exists
import com.davils.katalog.core.file.FileResult
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.fileLogging
import com.davils.kheck.katalog.fixture.files
import com.davils.knot.shutdown.report.TaskOutcome
import com.davils.knot.shutdown.shutdown
import com.davils.kore.kheck.info
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest

class FileLoggingShutdownsTest : FunSpec({
    test("closes the logging first and the file system after it") {
        runTest {
            val disk = Disk()
            val files = files(this, disk)
            val logging = fileLogging(files, disk)
            logging.logger("app").info { "last words" }

            val report = shutdown(backgroundScope) { fileLogging(logging = logging, fileSystem = files) }.initiate()

            report.tasks.map { task -> task.name.value } shouldContainExactly
                listOf("logging-close", "logging-file-system-close")
            report.tasks.forEach { task -> task.outcome.shouldBeInstanceOf<TaskOutcome.Completed>() }
            logging.isClosed shouldBe true
            files.isClosed shouldBe true
            disk.memory.textOf("app/app.log") shouldBe "last words\n"
            (files.exists(ACTIVE) is FileResult.Failure) shouldBe true
        }
    }
})
