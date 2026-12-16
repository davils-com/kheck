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
import com.davils.kore.core.size.mebibytes
import com.davils.kore.kheck.LogLevel
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val CONSOLE: String = "console"
private const val APP_LOG: String = "logs://app.log"
private const val KEY: String = "a-key-that-is-long-enough"
private val JSON: Json = Json { encodeDefaults = true }

private val ALL: LoggingSettings = LoggingSettings(
    level = LogLevel.Info,
    loggers = mapOf("app" to LoggerSettings(level = LogLevel.Debug, isAdditive = false, isCallerIncluded = true)),
    masking = MaskingSettings(
        isDefaultsIncluded = false,
        keys = listOf("pin"),
        mask = Mask.Partial(keepStart = 1, keepEnd = 2),
    ),
    sampling = SamplingSettings(
        rate = 0.5,
        alwaysFrom = LogLevel.Error,
        deduplication = DeduplicationSettings(window = 1.seconds, maxEntries = 2),
        limit = RateLimitSettings(records = 3, per = 1.seconds, key = RateLimitKey.PerField("user")),
    ),
    intake = IntakeSettings(capacity = 4, overflow = LogOverflow.Block(5.milliseconds)),
    enrichment = EnrichmentSettings(fields = mapOf("a" to "b"), isUserIncluded = true),
    sinks = mapOf(
        CONSOLE to ConsoleSinkSettings(
            target = ConsoleTarget.StandardError,
            format = FormatSettings(type = FormatType.Json, layout = JsonLayout.Logstash, colors = ColorMode.Always),
            overflow = LogOverflow.DropNewest,
            markers = listOf("AUDIT"),
        ),
        "file" to FileSinkSettings(
            path = APP_LOG,
            rotation = RotationSettings(maxSize = 1.mebibytes, interval = RotationInterval.Hourly, zone = "UTC"),
            retention = RetentionSettings(maxFiles = null, maxAge = null),
            compression = LogCompression.None,
            durability = Durability.Interval(2.seconds),
            lock = LockMode.None,
            lockTimeout = 1.seconds,
            maxWrite = 1.mebibytes,
            overflow = LogOverflow.DropOldest,
        ),
    ),
)

class SettingsValuesTest : FunSpec({
    test("survive a round trip through their serializers") {
        val text = JSON.encodeToString(LoggingSettings.serializer(), ALL)

        JSON.decodeFromString(LoggingSettings.serializer(), text) shouldBe ALL
        text shouldContain """"type":"file""""
        text shouldContain """"overflow":"block:5ms""""
        text shouldContain """"mask":"partial:1:2""""
        text shouldContain """"key":"field:user""""
        text shouldContain """"durability":"2s""""
        text shouldContain """"compression":"none""""
    }

    test("write the other forms of their values") {
        val other = LoggingSettings(
            masking = MaskingSettings(mask = Mask.Fixed("***")),
            sampling = SamplingSettings(
                limit = RateLimitSettings(records = 1, per = 1.seconds, key = RateLimitKey.PerLevel),
            ),
            sinks = mapOf(
                "file" to FileSinkSettings(
                    path = "logs://a.log",
                    compression = LogCompression.Gzip(9),
                    durability = Durability.OnClose,
                ),
            ),
        )

        val text = JSON.encodeToString(LoggingSettings.serializer(), other)

        JSON.decodeFromString(LoggingSettings.serializer(), text) shouldBe other
        text shouldContain """"compression":"gzip:9""""
        text shouldContain """"mask":"fixed:***""""
    }

    test("compare by value and never show a secret") {
        val sampling = checkNotNull(ALL.sampling)
        val values: List<Any> = listOf(
            ALL,
            ALL.loggers.getValue("app"),
            checkNotNull(ALL.masking),
            sampling,
            checkNotNull(sampling.deduplication),
            checkNotNull(sampling.limit),
            checkNotNull(ALL.intake),
            checkNotNull(ALL.enrichment),
            ALL.sinks.getValue(CONSOLE),
            ALL.sinks.getValue("file"),
            checkNotNull(ALL.sinks.getValue(CONSOLE).format),
            RotationSettings(),
            RetentionSettings(),
            IntegritySettings(key = Secret(KEY), algorithm = MacAlgorithm.HmacSha384),
        )

        values.forEach { value ->
            value shouldBe value
            value.hashCode() shouldBe value.hashCode()
            value shouldNotBe KEY
            value.toString() shouldNotContain KEY
        }
        IntegritySettings(key = Secret(KEY)).toString() shouldContain "key="
    }
})
