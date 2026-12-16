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

import com.davils.kheck.core.logging
import com.davils.kheck.core.mask.MaskingRules
import com.davils.kheck.core.sample.RateLimitKey
import com.davils.kheck.core.sink.LogOverflow
import com.davils.kheck.konfig.fixture.FULL
import com.davils.kheck.konfig.fixture.filesOf
import com.davils.kheck.konfig.fixture.storageOf
import com.davils.kheck.konfig.fixture.storeOf
import com.davils.kheck.konfig.settings.ConsoleSinkSettings
import com.davils.kheck.konfig.settings.EnrichmentSettings
import com.davils.kheck.konfig.settings.FileSinkSettings
import com.davils.kheck.konfig.settings.FormatSettings
import com.davils.kheck.konfig.settings.FormatType
import com.davils.kheck.konfig.settings.IntakeSettings
import com.davils.kheck.konfig.settings.LoggerSettings
import com.davils.kheck.konfig.settings.LoggingSettings
import com.davils.kheck.konfig.settings.MaskingSettings
import com.davils.kheck.konfig.settings.SamplingSettings
import com.davils.kheck.testing.RecordingDiagnostics
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.record.LogMarker
import com.davils.kore.kheck.record.LogValue
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val HALF: Double = 0.5
private const val INTAKE: Int = 4_096
private const val CAPACITY: Int = 1_024
private const val BATCH: Int = 64
private const val WAIT_MS: Int = 100
private const val CONSOLE: String = "console"

class SettingsApplicationTest : FunSpec({
    test("lays every section of a file over the logging") {
        runTest {
            val store = storeOf(this, storageOf(FULL))
            val settings = store.openOrThrow(loggingConfiguration).value.value
            val files = filesOf(this)

            val logging = logging(backgroundScope, StandardTestDispatcher(testScheduler)) {
                diagnostics = RecordingDiagnostics()
                settings(settings = settings, files = files)
            }
            val configuration = logging.configuration

            configuration.level shouldBe LogLevel.Info
            val logger = configuration.loggers.getValue("com.example.inventory")
            logger.level shouldBe LogLevel.Debug
            logger.isAdditive shouldBe false
            logger.isCallerIncluded shouldBe true
            logger.sinks shouldBe setOf("audit")
            configuration.masking.keys shouldContainAll listOf("password", "token")
            configuration.masking.rules shouldContainAll MaskingRules.PERSONAL_DATA
            configuration.masking.hashKey.shouldNotBeNull()
            configuration.sampling.rate shouldBe HALF
            configuration.sampling.limit?.key shouldBe RateLimitKey.PerLogger
            configuration.intake.capacity shouldBe INTAKE
            configuration.intake.overflow shouldBe LogOverflow.DropNewest
            configuration.enrichment["service"] shouldBe LogValue.Text("inventory")
            val audit = configuration.sinks.getValue("audit").options
            audit.isExclusive shouldBe true
            audit.markers shouldBe setOf(LogMarker.AUDIT)
            audit.fallback shouldBe CONSOLE
            audit.capacity shouldBe CAPACITY
            audit.maxBatch shouldBe BATCH
            audit.overflow shouldBe LogOverflow.Block(WAIT_MS.milliseconds)
            audit.integrity?.algorithm shouldBe MacAlgorithm.HmacSha512
            val console = configuration.sinks.getValue(CONSOLE)
            console.options.level shouldBe LogLevel.Warn
            logging.close(1.seconds)
            store.close()
        }
    }

    test("needs a file system for a file sink") {
        runTest {
            val store = storeOf(this, storageOf(FULL))
            val settings = store.openOrThrow(loggingConfiguration).value.value

            shouldThrow<IllegalArgumentException> {
                logging(backgroundScope, StandardTestDispatcher(testScheduler)) { settings(settings) }
            }
            store.close()
        }
    }

    test("leaves every value the file does not set to the code") {
        runTest {
            val files = filesOf(this)
            val settings = LoggingSettings(
                loggers = mapOf("app" to LoggerSettings()),
                masking = MaskingSettings(),
                sampling = SamplingSettings(),
                intake = IntakeSettings(),
                enrichment = EnrichmentSettings(),
                sinks = mapOf(
                    CONSOLE to ConsoleSinkSettings(format = FormatSettings()),
                    "json" to ConsoleSinkSettings(format = FormatSettings(type = FormatType.Json)),
                    "file" to FileSinkSettings(path = "logs://app.log"),
                ),
            )

            val logging = logging(backgroundScope, StandardTestDispatcher(testScheduler)) {
                diagnostics = RecordingDiagnostics()
                settings(settings = settings, files = files)
            }

            logging.configuration.level shouldBe LogLevel.Info
            logging.configuration.loggers
                .getValue("app")
                .isAdditive shouldBe true
            logging.configuration.sampling.rate shouldBe 1.0
            logging.configuration.sinks.keys shouldBe setOf(CONSOLE, "json", "file")
            logging.close(1.seconds)
        }
    }
})
