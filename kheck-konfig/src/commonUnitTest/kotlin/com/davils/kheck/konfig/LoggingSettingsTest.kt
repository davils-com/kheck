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

import com.davils.kheck.core.format.json.JsonLayout
import com.davils.kheck.core.mask.Mask
import com.davils.kheck.core.sample.RateLimitKey
import com.davils.kheck.core.sink.LogOverflow
import com.davils.kheck.core.style.ColorMode
import com.davils.kheck.core.terminal.ConsoleTarget
import com.davils.kheck.katalog.Durability
import com.davils.kheck.katalog.LockMode
import com.davils.kheck.katalog.LogCompression
import com.davils.kheck.katalog.rotation.RotationInterval
import com.davils.kheck.konfig.fixture.CHAIN_KEY
import com.davils.kheck.konfig.fixture.FULL
import com.davils.kheck.konfig.fixture.HASH_KEY
import com.davils.kheck.konfig.fixture.linesOf
import com.davils.kheck.konfig.fixture.storageOf
import com.davils.kheck.konfig.fixture.storeOf
import com.davils.kheck.konfig.settings.ConsoleSinkSettings
import com.davils.kheck.konfig.settings.FileSinkSettings
import com.davils.kheck.konfig.settings.FormatType
import com.davils.kheck.konfig.settings.LoggingSettings
import com.davils.konfig.store.ConfigOpenException
import com.davils.konfig.store.Opening
import com.davils.kore.core.size.gibibytes
import com.davils.kore.core.size.kibibytes
import com.davils.kore.core.size.mebibytes
import com.davils.kore.kheck.Limits
import com.davils.kore.kheck.LogLevel
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val LONG: Int = Limits.MAX_NAME_LENGTH + 1
private const val HALF: Double = 0.5
private const val RETAINED: Int = 90
private const val WRITE_KIB: Int = 512
private const val SINKS: String = "sinks:"
private const val FILE_TYPE: String = "    type: file"
private const val CONSOLE_TYPE: String = "    type: console"
private const val SAMPLING: String = "sampling:"
private const val MASKING: String = "masking:"
private const val ROTATION: String = "    rotation:"
private const val APP_FILE: String = "    path: logs://app.log"
private const val A_FILE: String = "    path: logs://a.log"

class LoggingSettingsTest : FunSpec({
    context("reading") {
        test("reads every section of a full file") {
            runTest {
                val settings = opened(this, FULL)

                settings.level shouldBe LogLevel.Info
                val logger = settings.loggers.getValue("com.example.inventory")
                logger.level shouldBe LogLevel.Debug
                logger.isAdditive shouldBe false
                logger.isCallerIncluded shouldBe true
                logger.sinks shouldBe listOf("audit")
                val masking = checkNotNull(settings.masking)
                masking.keys shouldBe listOf("password", "token")
                masking.rules shouldBe listOf("personal-data", "jwt")
                masking.mask shouldBe Mask.Hash
                checkNotNull(masking.hashKey).reveal() shouldBe HASH_KEY
                val sampling = checkNotNull(settings.sampling)
                sampling.rate shouldBe HALF
                sampling.alwaysFrom shouldBe LogLevel.Warn
                sampling.deduplication?.window shouldBe 30.seconds
                sampling.limit?.key shouldBe RateLimitKey.PerLogger
                settings.intake?.overflow shouldBe LogOverflow.DropNewest
                settings.enrichment?.fields shouldBe mapOf("service" to "inventory")
                val console = settings.sinks.getValue("console").shouldBeInstanceOf<ConsoleSinkSettings>()
                console.target shouldBe ConsoleTarget.StandardError
                console.format?.type shouldBe FormatType.Json
                console.format?.layout shouldBe JsonLayout.Ecs
                val audit = settings.sinks.getValue("audit").shouldBeInstanceOf<FileSinkSettings>()
                audit.path shouldBe "logs://app/audit.log"
                audit.isExclusive shouldBe true
                audit.overflow shouldBe LogOverflow.Block(100.milliseconds)
                audit.format?.colors shouldBe ColorMode.Never
                audit.rotation.maxSize shouldBe 32.mebibytes
                audit.rotation.interval shouldBe RotationInterval.Hourly
                audit.rotation.isRotatedOnStart shouldBe true
                audit.retention.maxAge shouldBe RETAINED.days
                audit.retention.maxTotalSize shouldBe 2.gibibytes
                audit.compression shouldBe LogCompression.Gzip(LogCompression.Gzip.MAX_LEVEL)
                audit.durability shouldBe Durability.EachBatch
                audit.lock shouldBe LockMode.Exclusive
                audit.lockTimeout shouldBe 2.seconds
                audit.maxWrite shouldBe WRITE_KIB.kibibytes
                val integrity = checkNotNull(audit.integrity)
                integrity.key.reveal() shouldBe CHAIN_KEY
                integrity.algorithm shouldBe MacAlgorithm.HmacSha512
            }
        }

        test("reads a missing or empty file as the defaults") {
            runTest {
                opened(this, null) shouldBe LoggingSettings()
                opened(this, "{}\n") shouldBe LoggingSettings()
            }
        }

        test("lets the environment override the file") {
            runTest {
                val settings = opened(this, linesOf("level: info"), mapOf("LOGGING_LEVEL" to "debug"))

                settings.level shouldBe LogLevel.Debug
            }
        }

        test("reads the defaults of rotation and retention and turns them off with null") {
            runTest {
                val settings = opened(
                    this,
                    linesOf(
                        SINKS,
                        "  file:",
                        FILE_TYPE,
                        APP_FILE,
                        ROTATION,
                        "      maxSize: null",
                        "    retention:",
                        "      maxFiles: null",
                    ),
                )

                val file = settings.sinks.getValue("file").shouldBeInstanceOf<FileSinkSettings>()
                file.rotation.maxSize shouldBe null
                file.rotation.interval shouldBe RotationInterval.Daily
                file.retention.maxFiles shouldBe null
                file.retention.maxAge shouldBe 30.days
            }
        }
    }

    context("refusing") {
        test("refuses keys it does not know") {
            runTest {
                pointersOf(this, linesOf("levl: info")) shouldContain "/levl"
            }
        }

        test("refuses a secret written as plain text") {
            runTest {
                pointersOf(this, linesOf(MASKING, "  hashKey: hash-key-0123456789")) shouldContain "/masking/hashKey"
            }
        }

        test("refuses values it cannot read") {
            runTest {
                val texts = listOf(
                    linesOf("level: loud"),
                    linesOf(SAMPLING, "  deduplication:", "    window: soon"),
                    linesOf("intake:", "  overflow: block:later"),
                    linesOf(MASKING, "  mask: partial:x:1"),
                    linesOf(SAMPLING, "  limit:", "    records: 1", "    per: 1s", "    key: field:"),
                    linesOf(SINKS, "  f:", FILE_TYPE, A_FILE, ROTATION, "      maxSize: huge"),
                    linesOf(SINKS, "  f:", FILE_TYPE, A_FILE, "    durability: sometimes"),
                    linesOf(SINKS, "  f:", FILE_TYPE, A_FILE, "    compression: zip"),
                    linesOf(SINKS, "  c:", CONSOLE_TYPE, "    target: printer"),
                )

                texts.forEach { text -> invalid(this, text) }
            }
        }

        test("refuses settings that cannot work, at their place") {
            runTest {
                pointersOf(this, linesOf(MASKING, "  rules: [nonsense]")) shouldContain "/masking/rules/0"
                pointersOf(
                    this,
                    linesOf(MASKING, $$"  hashKey: ${env:SHORT_KEY}"),
                    mapOf("SHORT_KEY" to "short"),
                ) shouldContain
                    "/masking/hashKey"
                pointersOf(this, linesOf(SAMPLING, "  rate: 2")) shouldContain "/sampling/rate"
                pointersOf(this, linesOf(SAMPLING, "  rate: -1")) shouldContain "/sampling/rate"
                pointersOf(
                    this,
                    linesOf(SINKS, "  c:", CONSOLE_TYPE, "    markers: [${"M".repeat(LONG)}]"),
                ) shouldContain
                    "/sinks/c/markers/0"
                pointersOf(
                    this,
                    linesOf(SAMPLING, "  deduplication:", "    window: 0s", "    maxEntries: 0"),
                ) shouldContain
                    "/sampling/deduplication/maxEntries"
                pointersOf(this, linesOf(SAMPLING, "  limit:", "    records: 0", "    per: 0s")) shouldContain
                    "/sampling/limit/per"
                pointersOf(this, linesOf(SINKS, "  f:", FILE_TYPE, "    path: nowhere")) shouldContain
                    "/sinks/f/path"
                pointersOf(this, linesOf(SINKS, "  c:", CONSOLE_TYPE, "    markers: ['']")) shouldContain
                    "/sinks/c/markers/0"
                pointersOf(
                    this,
                    linesOf(SINKS, "  c:", CONSOLE_TYPE, "    format:", "      zone: Mars/Base"),
                ) shouldContain
                    "/sinks/c/format/zone"
                pointersOf(
                    this,
                    linesOf(
                        SINKS,
                        "  f:",
                        FILE_TYPE,
                        A_FILE,
                        ROTATION,
                        "      zone: Mars/Base",
                    ),
                ) shouldContain "/sinks/f/rotation/zone"
                pointersOf(
                    this,
                    linesOf(SINKS, "  c:", CONSOLE_TYPE, "    integrity:", $$"      key: ${env:SHORT_KEY}"),
                    mapOf("SHORT_KEY" to "short"),
                ) shouldContain "/sinks/c/integrity/key"
            }
        }
    }
})

private suspend fun opened(
    scope: TestScope,
    text: String?,
    variables: Map<String, String> = emptyMap(),
): LoggingSettings {
    val store = storeOf(scope, storageOf(text), variables)
    val config = store.openOrThrow(loggingConfiguration) { environmentPrefix = DEFAULT_ENVIRONMENT_PREFIX }
    val settings = config.value.value
    store.close()
    return settings
}

private suspend fun invalid(scope: TestScope, text: String) {
    val store = storeOf(scope, storageOf(text))
    shouldThrow<ConfigOpenException> { store.openOrThrow(loggingConfiguration) }
    store.close()
}

private suspend fun pointersOf(
    scope: TestScope,
    text: String,
    variables: Map<String, String> = emptyMap(),
): List<String> {
    val store = storeOf(scope, storageOf(text), variables)
    val opening = store.open(loggingConfiguration)
    store.close()
    val invalid = opening.shouldBeInstanceOf<Opening.Invalid>()
    return invalid.diagnostics.map { diagnostic -> diagnostic.pointer.toString() }
}
