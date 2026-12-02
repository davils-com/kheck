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

package com.davils.kheck.katalog.retention

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.size.DataSize
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * Configures which archives a file sink keeps inside `retention { }`.
 *
 * After every rotation the sink lists the archives of its log, newest first, and deletes every archive that lies
 * beyond [maxFiles], is older than [maxAge] or makes the archives together larger than [maxTotalSize], together
 * with its integrity chain. Only names the sink itself gives are considered: the active log, its lock, its chain and
 * every other file of the directory are never deleted. The age of an archive counts from the end of the day its
 * period started. Not safe for use from several threads.
 *
 * @since 2.0.0
 */
@DavilsDsl
public class RetentionBuilder internal constructor() : ValidatingBuilder<RetentionConfiguration>() {
    /**
     * Names the retention in a report.
     *
     * @since 2.0.0
     */
    override val subject: String get() = "retention"

    /**
     * The most archives kept, zero or more; 30 by default, `null` for no limit.
     *
     * @since 2.0.0
     */
    public var maxFiles: Int? = DEFAULT_MAX_FILES

    /**
     * The oldest archive kept, positive; 30 days by default, `null` for no limit.
     *
     * @since 2.0.0
     */
    public var maxAge: Duration? = DEFAULT_MAX_AGE

    /**
     * The most bytes all archives take together; `null`, no limit, by default.
     *
     * @since 2.0.0
     */
    public var maxTotalSize: DataSize? = null

    /**
     * Creates the configuration.
     *
     * @return the configuration, validated afterwards.
     * @since 2.0.0
     */
    override fun assemble(): RetentionConfiguration =
        RetentionConfiguration(maxFiles = maxFiles, maxAge = maxAge, maxTotalSize = maxTotalSize)

    /**
     * The defaults of a retention.
     *
     * @since 2.0.0
     */
    public companion object {
        /**
         * The default of [maxFiles].
         *
         * @since 2.0.0
         */
        public const val DEFAULT_MAX_FILES: Int = 30

        /**
         * The default of [maxAge].
         *
         * @since 2.0.0
         */
        public val DEFAULT_MAX_AGE: Duration = 30.days
    }
}
