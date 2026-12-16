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

package com.davils.kheck.konfig.settings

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
import com.davils.konfig.core.secret.Secret
import com.davils.kore.core.size.gibibytes
import com.davils.kore.core.size.kibibytes
import com.davils.kore.core.size.mebibytes
import com.davils.kore.kheck.LogLevel
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val OTHER: String = "other"
private val WITH_DEFAULTS: Json = Json { encodeDefaults = true }
private val WITHOUT_DEFAULTS: Json = Json { encodeDefaults = false }
private val SECRET: Secret = Secret("a-key-that-is-long-enough")
private val FORMAT: FormatSettings =
    FormatSettings(type = FormatType.Json, layout = JsonLayout.Ecs, colors = ColorMode.Never, zone = "UTC")
private val INTEGRITY: IntegritySettings = IntegritySettings(key = SECRET, algorithm = MacAlgorithm.HmacSha512)
private val ROTATION: RotationSettings =
    RotationSettings(maxSize = 8.mebibytes, interval = RotationInterval.Hourly, zone = "UTC", isRotatedOnStart = true)
private val RETENTION: RetentionSettings = RetentionSettings(maxFiles = 3, maxAge = 2.days, maxTotalSize = 1.gibibytes)
private val DEDUPLICATION: DeduplicationSettings = DeduplicationSettings(window = 2.seconds, maxEntries = 3)
private val LIMIT: RateLimitSettings = RateLimitSettings(records = 4, per = 2.seconds, key = RateLimitKey.PerLogger)
private val SAMPLING: SamplingSettings =
    SamplingSettings(rate = 0.25, alwaysFrom = LogLevel.Error, deduplication = DEDUPLICATION, limit = LIMIT)
private val CONSOLE: ConsoleSinkSettings = ConsoleSinkSettings(
    target = ConsoleTarget.StandardError,
    level = LogLevel.Warn,
    format = FORMAT,
    overflow = LogOverflow.DropNewest,
    capacity = 2,
    maxBatch = 1,
    markers = listOf("AUDIT"),
    isExclusive = true,
    fallback = "file",
)
private val FILE: FileSinkSettings = FileSinkSettings(
    path = "logs://app.log",
    rotation = ROTATION,
    retention = RETENTION,
    compression = LogCompression.Gzip(1),
    durability = Durability.OnClose,
    lock = LockMode.None,
    lockTimeout = 1.seconds,
    maxWrite = 4.kibibytes,
    level = LogLevel.Debug,
    format = FORMAT,
    overflow = LogOverflow.Block(1.milliseconds),
    capacity = 2,
    maxBatch = 1,
    markers = listOf("SECURITY"),
    isExclusive = true,
    fallback = "console",
)
private val FULL: LoggingSettings = LoggingSettings(
    level = LogLevel.Trace,
    loggers = mapOf(
        "app" to LoggerSettings(level = LogLevel.Off, isAdditive = true, isCallerIncluded = false, sinks = listOf("x")),
    ),
    masking = MaskingSettings(isDefaultsIncluded = true, keys = listOf("a"), rules = listOf("jwt"), mask = Mask.Remove),
    sampling = SAMPLING,
    intake = IntakeSettings(capacity = 1, overflow = LogOverflow.DropOldest),
    enrichment = EnrichmentSettings(
        fields = mapOf("a" to "b"),
        isHostnameIncluded = true,
        isProcessIdIncluded = true,
        isUserIncluded = true,
    ),
    sinks = mapOf("console" to CONSOLE, "file" to FILE),
)

class SettingsSerializationTest : FunSpec({
    test("keeps every value through both encodings, with and without defaults") {
        roundTrips(serializer = LoggingSettings.serializer(), defaults = LoggingSettings(), full = FULL)
        roundTrips(
            serializer = LoggerSettings.serializer(),
            defaults = LoggerSettings(),
            full = FULL.loggers.getValue("app"),
        )
        roundTrips(
            serializer = MaskingSettings.serializer(),
            defaults = MaskingSettings(),
            full = checkNotNull(FULL.masking),
        )
        roundTrips(serializer = SamplingSettings.serializer(), defaults = SamplingSettings(), full = SAMPLING)
        roundTrips(
            serializer = DeduplicationSettings.serializer(),
            defaults = DeduplicationSettings(),
            full = DEDUPLICATION,
        )
        roundTrips(serializer = RateLimitSettings.serializer(), defaults = RateLimitSettings(), full = LIMIT)
        roundTrips(
            serializer = IntakeSettings.serializer(),
            defaults = IntakeSettings(),
            full = checkNotNull(FULL.intake),
        )
        roundTrips(
            serializer = EnrichmentSettings.serializer(),
            defaults = EnrichmentSettings(),
            full = checkNotNull(FULL.enrichment),
        )
        roundTrips(serializer = FormatSettings.serializer(), defaults = FormatSettings(), full = FORMAT)
        roundTrips(serializer = RotationSettings.serializer(), defaults = RotationSettings(), full = ROTATION)
        roundTrips(serializer = RetentionSettings.serializer(), defaults = RetentionSettings(), full = RETENTION)
        roundTrips(serializer = ConsoleSinkSettings.serializer(), defaults = ConsoleSinkSettings(), full = CONSOLE)
        roundTrips(serializer = FileSinkSettings.serializer(), defaults = FileSinkSettings(), full = FILE)
    }

    test("writes a secret as redacted and reads it back as written") {
        val sinks = listOf(
            ConsoleSinkSettings(integrity = INTEGRITY),
            FileSinkSettings(path = "logs://a.log", integrity = INTEGRITY),
        )
        val masking = MaskingSettings(hashKey = SECRET)

        sinks.forEach { sink ->
            val text = WITH_DEFAULTS.encodeToString(SinkSettings.serializer(), sink)
            val decoded = WITH_DEFAULTS.decodeFromString(SinkSettings.serializer(), text)
            val key = checkNotNull(decoded.integrity).key
            key.reveal() shouldNotBe SECRET.reveal()
        }
        val text = WITHOUT_DEFAULTS.encodeToString(MaskingSettings.serializer(), masking)
        val decoded = WITHOUT_DEFAULTS.decodeFromString(MaskingSettings.serializer(), text)
        checkNotNull(decoded.hashKey).reveal() shouldNotBe SECRET.reveal()
        listOf(WITH_DEFAULTS, WITHOUT_DEFAULTS).forEach { json ->
            listOf(IntegritySettings(), INTEGRITY).forEach { integrity ->
                val written = json.encodeToString(IntegritySettings.serializer(), integrity)
                json.decodeFromString(IntegritySettings.serializer(), written).algorithm shouldBe integrity.algorithm
            }
        }
    }
})

private fun <T> roundTrips(serializer: KSerializer<T>, defaults: T, full: T) {
    defaults shouldNotBe full
    full shouldNotBe OTHER
    listOf(WITH_DEFAULTS, WITHOUT_DEFAULTS).forEach { json ->
        listOf(defaults, full).forEach { value ->
            val text = json.encodeToString(serializer, value)
            json.decodeFromString(serializer, text) shouldBe value
        }
    }
}
