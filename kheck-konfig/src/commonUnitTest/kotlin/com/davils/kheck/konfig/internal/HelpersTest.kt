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

package com.davils.kheck.konfig.internal

import com.davils.kheck.core.mask.MaskingRules
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

class HelpersTest : FunSpec({
    test("finds masking rules by name and by group and skips unknown names") {
        MaskingRuleNames.rulesOf(
            listOf("jwt", "secrets", "nonsense"),
        ) shouldContainExactlyInAnyOrder MaskingRules.SECRETS
        MaskingRuleNames.isKnown("personal-data") shouldBe true
        MaskingRuleNames.isKnown("nonsense") shouldBe false
    }

    test("knows time zones and falls back to that of the system") {
        Zones.isKnown("UTC") shouldBe true
        Zones.isKnown("Mars/Base") shouldBe false
        Zones.of(null) shouldBe TimeZoneContext.System.currentTimeZone()
        Zones.of("UTC") shouldBe TimeZone.UTC
    }
})
