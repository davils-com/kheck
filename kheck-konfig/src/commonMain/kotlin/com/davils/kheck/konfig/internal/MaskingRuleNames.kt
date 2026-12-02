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

import com.davils.kheck.core.mask.MaskingRule
import com.davils.kheck.core.mask.MaskingRules

internal object MaskingRuleNames {
    private const val SECRETS: String = "secrets"
    private const val PERSONAL_DATA: String = "personal-data"

    private val groups: Map<String, List<MaskingRule>> = buildMap {
        put(SECRETS, MaskingRules.SECRETS)
        put(PERSONAL_DATA, MaskingRules.PERSONAL_DATA)
        (MaskingRules.SECRETS + MaskingRules.PERSONAL_DATA).forEach { rule -> put(rule.name, listOf(rule)) }
    }

    fun isKnown(name: String): Boolean = name in groups

    fun rulesOf(names: List<String>): List<MaskingRule> = names.flatMap { name -> groups[name].orEmpty() }.distinct()
}
