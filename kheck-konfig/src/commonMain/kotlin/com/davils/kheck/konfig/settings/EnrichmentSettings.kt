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

import com.davils.kheck.konfig.internal.shown
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The fields every record carries, the section `enrichment`; it replaces the enrichment the code of the application
 * declared.
 *
 * @property fields fields with a fixed text, such as `service: inventory`.
 * @property isHostnameIncluded whether records carry the name of the host as `host.name`.
 * @property isProcessIdIncluded whether records carry the id of the process as `process.pid`, where the platform has
 * one.
 * @property isUserIncluded whether records carry the name of the user as `user.name`.
 * @since 2.0.0
 */
@Serializable
public class EnrichmentSettings(
    public val fields: Map<String, String> = emptyMap(),
    @SerialName("hostname")
    public val isHostnameIncluded: Boolean = false,
    @SerialName("processId")
    public val isProcessIdIncluded: Boolean = false,
    @SerialName("user")
    public val isUserIncluded: Boolean = false,
) {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "fields" to fields,
            "isHostnameIncluded" to isHostnameIncluded,
            "isProcessIdIncluded" to isProcessIdIncluded,
            "isUserIncluded" to isUserIncluded,
        )

    /**
     * Compares by value: two [EnrichmentSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [EnrichmentSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is EnrichmentSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "EnrichmentSettings", facts = facts)
}
