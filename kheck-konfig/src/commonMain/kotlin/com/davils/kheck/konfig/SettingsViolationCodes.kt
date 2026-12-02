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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The codes of the violations the logging settings of a file report, all below `kheck.konfig`.
 *
 * Codes are a contract: once released, a code keeps its meaning.
 *
 * @since 2.0.0
 */
public object SettingsViolationCodes {
    /**
     * A masking rule names no rule of kheck.
     *
     * @since 2.0.0
     */
    public val UNKNOWN_MASKING_RULE: ViolationCode = code("unknown-masking-rule")

    /**
     * A key has fewer than 16 bytes.
     *
     * @since 2.0.0
     */
    public val WEAK_KEY: ViolationCode = code("weak-key")

    /**
     * A time zone is not known.
     *
     * @since 2.0.0
     */
    public val UNKNOWN_ZONE: ViolationCode = code("unknown-zone")

    /**
     * The path of a file sink names no file of katalog.
     *
     * @since 2.0.0
     */
    public val INVALID_PATH: ViolationCode = code("invalid-path")

    /**
     * A marker is blank or too long.
     *
     * @since 2.0.0
     */
    public val INVALID_MARKER: ViolationCode = code("invalid-marker")

    /**
     * A rate, a suppression of repeated records or a limit of records is out of range.
     *
     * @since 2.0.0
     */
    public val INVALID_SAMPLING: ViolationCode = code("invalid-sampling")

    private fun code(name: String): ViolationCode = ViolationCode("kheck.konfig.$name")
}
