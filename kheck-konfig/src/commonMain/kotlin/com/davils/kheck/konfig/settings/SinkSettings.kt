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

import com.davils.kheck.core.sink.LogOverflow
import com.davils.kore.core.validation.Validatable
import com.davils.kore.kheck.LogLevel
import kotlinx.serialization.Serializable

/**
 * A sink of the logging as the section `sinks` describes it, by its `type`: [ConsoleSinkSettings] for `console` and
 * [FileSinkSettings] for `file`. A sink the code of the application declares, such as a custom sink, is not described
 * here; a logger or a fallback in the file may still name it.
 *
 * @since 2.0.0
 */
@Serializable
public sealed class SinkSettings : Validatable {
    /**
     * The lowest level the sink writes, or `null` for `trace`, so the loggers decide.
     *
     * @since 2.0.0
     */
    public abstract val level: LogLevel?

    /**
     * How the sink encodes records, or `null` for plain text.
     *
     * @since 2.0.0
     */
    public abstract val format: FormatSettings?

    /**
     * What happens to a record when the queue is full, or `null` for `drop-oldest`.
     *
     * @since 2.0.0
     */
    public abstract val overflow: LogOverflow?

    /**
     * The most records waiting, or `null` for 8 192.
     *
     * @since 2.0.0
     */
    public abstract val capacity: Int?

    /**
     * The most records written at once, or `null` for 512.
     *
     * @since 2.0.0
     */
    public abstract val maxBatch: Int?

    /**
     * The markers of which a record must carry one; empty for every record.
     *
     * @since 2.0.0
     */
    public abstract val markers: List<String>

    /**
     * Whether only loggers that name the sink write to it.
     *
     * @since 2.0.0
     */
    public abstract val isExclusive: Boolean

    /**
     * The name of the sink that takes the batches this sink failed to write, or `null` for none.
     *
     * @since 2.0.0
     */
    public abstract val fallback: String?

    /**
     * The integrity chain that seals every line, or `null` for none.
     *
     * @since 2.0.0
     */
    public abstract val integrity: IntegritySettings?
}
