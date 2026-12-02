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

import com.davils.kheck.core.mask.Mask
import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.KeyMaterial
import com.davils.kheck.konfig.internal.MaskingRuleNames
import com.davils.kheck.konfig.internal.serializer.MaskSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.konfig.core.secret.Secret
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The masking of field values and messages, the section `masking`; it replaces the masking the code of the application
 * declared.
 *
 * @property isDefaultsIncluded whether the keys and rules of secrets kheck ships stay active, or `null` for `true`.
 * @property keys the names of fields whose values are masked, such as `password`.
 * @property rules the rules of kheck that mask matching text, by name such as `jwt`, or the groups `secrets` and
 * `personal-data`.
 * @property mask how a masked value is shown: `full`, `hash`, `remove`, `partial:<start>:<end>` or `fixed:<text>`;
 * `null` for `full`.
 * @property hashKey the key of the mask `hash`, at least 16 bytes, as a reference such as `${env:LOG_HASH_KEY}`; never
 * a plain text.
 * @since 2.0.0
 */
@Serializable
public class MaskingSettings(
    @SerialName("defaults")
    public val isDefaultsIncluded: Boolean? = null,
    public val keys: List<String> = emptyList(),
    public val rules: List<String> = emptyList(),
    @Serializable(with = MaskSerializer::class)
    public val mask: Mask? = null,
    public val hashKey: Secret? = null,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "isDefaultsIncluded" to isDefaultsIncluded,
            "keys" to keys,
            "rules" to rules,
            "mask" to mask,
            "hashKey" to hashKey,
        )

    /**
     * Checks that every rule is known and that the key of the hash has at least 16 bytes.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        each(::rules, rules) { name ->
            if (!MaskingRuleNames.isKnown(name)) {
                fail(message = "names no masking rule of kheck", code = SettingsViolationCodes.UNKNOWN_MASKING_RULE)
            }
        }
        val isShort = hashKey?.let(KeyMaterial::isShort) == true
        if (isShort) fail(property = ::hashKey, message = KeyMaterial.SHORT, code = SettingsViolationCodes.WEAK_KEY)
    }

    /**
     * Compares by value: two [MaskingSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [MaskingSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is MaskingSettings && facts == other.facts

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 2.0.0
     */
    override fun hashCode(): Int = facts.hashCode()

    /**
     * Shows the settings; a secret shows as redacted.
     *
     * @return the settings as text.
     * @since 2.0.0
     */
    override fun toString(): String = shown(name = "MaskingSettings", facts = facts)
}
