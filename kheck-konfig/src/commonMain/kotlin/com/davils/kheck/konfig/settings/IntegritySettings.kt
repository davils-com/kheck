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

import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.KeyMaterial
import com.davils.kheck.konfig.internal.serializer.AlgorithmSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.konfig.core.secret.Secret
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.krypt.core.algorithm.MacAlgorithm
import kotlinx.serialization.Serializable

/**
 * The integrity chain of a sink, `integrity` of a sink.
 *
 * @property key the key of the chain, at least 16 bytes, as a reference such as `${file:/run/secrets/log-key}`;
 * required.
 * @property algorithm `hmac-sha256`, `hmac-sha384` or `hmac-sha512`; `hmac-sha256` by default.
 * @since 2.0.0
 */
@Serializable
public class IntegritySettings(
    public val key: Secret = Secret(""),
    @Serializable(with = AlgorithmSerializer::class)
    public val algorithm: MacAlgorithm = MacAlgorithm.HmacSha256,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "key" to key,
            "algorithm" to algorithm,
        )

    /**
     * Checks that the key has at least 16 bytes.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        val isShort = KeyMaterial.isShort(key)
        if (isShort) fail(property = ::key, message = KeyMaterial.SHORT, code = SettingsViolationCodes.WEAK_KEY)
    }

    /**
     * Compares by value: two [IntegritySettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [IntegritySettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is IntegritySettings && facts == other.facts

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
    override fun toString(): String = shown(name = "IntegritySettings", facts = facts)
}
