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

package com.davils.kheck.konfig

import com.davils.katalog.core.memory.memoryProvider
import com.davils.kheck.core.Closure
import com.davils.kheck.core.sink.custom.sink
import com.davils.kheck.konfig.fixture.filesOf
import com.davils.kheck.konfig.fixture.linesOf
import com.davils.kheck.konfig.fixture.storageOf
import com.davils.kheck.konfig.fixture.storeOf
import com.davils.kheck.konfig.settings.ConsoleSinkSettings
import com.davils.kheck.konfig.settings.FileSinkSettings
import com.davils.kheck.konfig.settings.IntakeSettings
import com.davils.kheck.konfig.settings.LoggingSettings
import com.davils.kheck.konfig.settings.SamplingSettings
import com.davils.kheck.konfig.settings.SinkSettings
import com.davils.kheck.testing.CapturingSink
import com.davils.kheck.testing.RecordingDiagnostics
import com.davils.konfig.store.ConfigOpenException
import com.davils.konfig.store.ConfigResult
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.info
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val CAPTURE: String = "capture"
private const val APP: String = "app"
private const val INFO: String = "level: info"
private const val CAPACITY: Int = 4_096
private const val RAISED_CAPACITY: Int = 8_192
private val SETTLE: Duration = 1.milliseconds

class FollowedLoggingTest : FunSpec({
    test("starts from the file and writes to a file sink of katalog") {
        runTest {
            val provider = memoryProvider()
            val files = filesOf(this, provider)
            val storage = storageOf(linesOf("sinks:", "  file:", "    type: file", "    path: logs://app.log"))
            val followed = storeOf(this, storage).logging(
                scope = backgroundScope,
                dispatcher = StandardTestDispatcher(testScheduler),
                files = files,
            ) { diagnostics = RecordingDiagnostics() }

            followed.logging.logger(APP).info { "written" }
            followed.close().shouldBeInstanceOf<Closure.Completed>()

            provider.textOf("app.log")?.endsWith("written\n") shouldBe true
        }
    }

    test("applies every change of the file and keeps the logging when a change is refused") {
        runTest {
            val capture = CapturingSink()
            val diagnostics = RecordingDiagnostics()
            val followed = storeOf(this, storageOf(linesOf(INFO))).logging(
                scope = backgroundScope,
                dispatcher = StandardTestDispatcher(testScheduler),
            ) {
                this.diagnostics = diagnostics
                sink(CAPTURE, capture)
            }
            val logging = followed.logging

            val applied = followed.config.update { settings -> settings.with(level = LogLevel.Debug) }
            applied.shouldBeInstanceOf<ConfigResult.Applied>()
            delay(SETTLE)
            logging.configuration.level shouldBe LogLevel.Debug

            followed.config.update { settings -> settings.with(sampling = SamplingSettings(rate = 0.5)) }
            followed.config.update { settings -> settings.with(level = LogLevel.Warn) }
            delay(SETTLE)

            logging.configuration.level shouldBe LogLevel.Warn
            followed.close()
        }
    }

    test("reports a change the logging refuses and keeps the running logging") {
        runTest {
            val diagnostics = RecordingDiagnostics()
            val followed = storeOf(this, storageOf(linesOf(INFO))).logging(
                scope = backgroundScope,
                dispatcher = StandardTestDispatcher(testScheduler),
            ) { this.diagnostics = diagnostics }

            followed.config.update { settings ->
                settings.with(level = LogLevel.Error, sinks = mapOf("bad" to badConsole()))
            }
            delay(SETTLE)

            followed.logging.configuration.level shouldBe LogLevel.Info
            diagnostics.messages.joinToString() shouldContain "rejected the logging settings"
            followed.close()
        }
    }

    test("reports a change it cannot apply and keeps the running logging") {
        runTest {
            val diagnostics = RecordingDiagnostics()
            val followed = storeOf(this, storageOf(linesOf(INFO))).logging(
                scope = backgroundScope,
                dispatcher = StandardTestDispatcher(testScheduler),
            ) { this.diagnostics = diagnostics }

            followed.config.update { settings ->
                settings.with(sinks = mapOf("file" to FileSinkSettings(path = "logs://app.log")))
            }
            delay(SETTLE)

            diagnostics.messages.joinToString() shouldContain "could not apply the logging settings"
            followed.close()
        }
    }

    test("holds a change of the intake back until a restart") {
        runTest {
            val followed = storeOf(this, storageOf(linesOf("intake:", "  capacity: $CAPACITY"))).logging(
                scope = backgroundScope,
                dispatcher = StandardTestDispatcher(testScheduler),
            ) { diagnostics = RecordingDiagnostics() }

            followed.config.update { settings -> settings.with(intake = IntakeSettings(capacity = RAISED_CAPACITY)) }
            delay(SETTLE)

            followed.logging.configuration.intake.capacity shouldBe CAPACITY
            val pending = followed.config.pendingRestart.value
            pending.map { pointer -> pointer.toString() } shouldContain "/intake"
            followed.close()
        }
    }

    test("refuses to start from settings the logging refuses") {
        runTest {
            val store = storeOf(this, storageOf(linesOf("intake:", "  capacity: 0")))

            shouldThrow<ValidationException> {
                store.logging(scope = backgroundScope, dispatcher = StandardTestDispatcher(testScheduler)) {
                    diagnostics = RecordingDiagnostics()
                }
            }
            store.configs shouldBe emptyList()
        }
    }

    test("refuses to start from a file it cannot read") {
        runTest {
            val store = storeOf(this, storageOf(linesOf("level: loud")))

            shouldThrow<ConfigOpenException> {
                store.logging(scope = backgroundScope, dispatcher = StandardTestDispatcher(testScheduler))
            }
        }
    }
})

private fun badConsole(): ConsoleSinkSettings = ConsoleSinkSettings(capacity = 0)

private fun LoggingSettings.with(
    level: LogLevel? = this.level,
    sampling: SamplingSettings? = this.sampling,
    intake: IntakeSettings? = this.intake,
    sinks: Map<String, SinkSettings> = this.sinks,
): LoggingSettings = LoggingSettings(
    level = level,
    loggers = loggers,
    masking = masking,
    sampling = sampling,
    intake = intake,
    enrichment = enrichment,
    sinks = sinks,
)
