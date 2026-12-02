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

package com.davils.kheck.konfig.internal.serializer

import com.davils.kheck.core.mask.Mask
import com.davils.kheck.core.sample.RateLimitKey
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class SerializersTest : FunSpec({
    test("read every form of a value") {
        read(MaskSerializer, "fixed:***") shouldBe Mask.Fixed("***")
        read(MaskSerializer, "partial:1:2") shouldBe Mask.Partial(keepStart = 1, keepEnd = 2)
        read(RateLimitKeySerializer, "field:user") shouldBe RateLimitKey.PerField("user")
        read(RateLimitKeySerializer, "level") shouldBe RateLimitKey.PerLevel
    }

    test("refuse text that is no value and name what they expect") {
        val refused = listOf(
            MaskSerializer to "partial:1",
            MaskSerializer to "partial:a:b",
            MaskSerializer to "masked",
            RateLimitKeySerializer to "field:",
            RateLimitKeySerializer to "user",
            OverflowSerializer to "block:",
            CompressionSerializer to "gzip:x",
            DurabilitySerializer to "later",
            DataSizeSerializer to "much",
            DurationSerializer to "soon",
            LevelSerializer to "loud",
        )

        refused.forEach { (serializer, text) ->
            val failure = shouldThrow<SerializationException> { read(serializer, text) }
            failure.message shouldContain "must be"
        }
    }
})

private fun <T> read(serializer: KSerializer<T>, text: String): T = Json.decodeFromString(serializer, "\"$text\"")
