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

package com.davils.kheck.katalog.rotation

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.mebibytes
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

/**
 * Configures when a file sink rotates its log inside `rotation { }`.
 *
 * A rotation moves the active log to an archive named after the day its period started, such as
 * `app.2026-12-02.1.log`, and starts a new log. The sink rotates before a line that would make the log larger than
 * [maxSize] and before the first line after the end of a period of [interval]; a log that is still empty is never
 * rotated. Not safe for use from several threads.
 *
 * @since 2.0.0
 */
@DavilsDsl
public class RotationBuilder internal constructor() : ValidatingBuilder<RotationConfiguration>() {
    /**
     * Names the rotation in a report.
     *
     * @since 2.0.0
     */
    override val subject: String get() = "rotation"

    /**
     * The largest log before it rotates, at least 1 KiB; 32 MiB by default, `null` for no rotation by size.
     *
     * @since 2.0.0
     */
    public var maxSize: DataSize? = DEFAULT_MAX_SIZE

    /**
     * The period of a log; [RotationInterval.Daily] by default, `null` for no rotation by time.
     *
     * @since 2.0.0
     */
    public var interval: RotationInterval? = RotationInterval.Daily

    /**
     * The time zone of the periods, of the dates in the names of archives and of the ages of the retention; the zone
     * of the system by default. On WebAssembly a named zone needs the time zone database of `kotlinx-datetime`.
     *
     * @since 2.0.0
     */
    public var zone: TimeZone = TimeZoneContext.System.currentTimeZone()

    /**
     * Whether a log that is not empty is archived when the sink opens, so every start of the application begins a
     * new log; `false` by default.
     *
     * @since 2.0.0
     */
    public var isRotatedOnStart: Boolean = false

    /**
     * Creates the configuration.
     *
     * @return the configuration, validated afterwards.
     * @since 2.0.0
     */
    override fun assemble(): RotationConfiguration = RotationConfiguration(
        maxSize = maxSize,
        interval = interval,
        zone = zone,
        isRotatedOnStart = isRotatedOnStart,
    )

    /**
     * The defaults of a rotation.
     *
     * @since 2.0.0
     */
    public companion object {
        /**
         * The default of [maxSize].
         *
         * @since 2.0.0
         */
        public val DEFAULT_MAX_SIZE: DataSize = 32.mebibytes
    }
}
