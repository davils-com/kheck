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

import com.davils.katalog.core.path.Path
import com.davils.kheck.core.sink.LogOverflow
import com.davils.kheck.katalog.Durability
import com.davils.kheck.katalog.LockMode
import com.davils.kheck.katalog.LogCompression
import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.checkSink
import com.davils.kheck.konfig.internal.nested
import com.davils.kheck.konfig.internal.serializer.CompressionSerializer
import com.davils.kheck.konfig.internal.serializer.DataSizeSerializer
import com.davils.kheck.konfig.internal.serializer.DurabilitySerializer
import com.davils.kheck.konfig.internal.serializer.DurationSerializer
import com.davils.kheck.konfig.internal.serializer.LevelSerializer
import com.davils.kheck.konfig.internal.serializer.LockSerializer
import com.davils.kheck.konfig.internal.serializer.OverflowSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.LogLevel
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration

private const val INVALID_PATH: String = "must name a file of katalog, such as logs://app.log"

/**
 * A sink that writes to a file of the file system of katalog the application hands over, `type: file`.
 *
 * @property path the log, a path of katalog such as `logs://app.log`; required.
 * @property rotation when the log rotates; daily and at 32 MiB by default.
 * @property retention which archives are kept; 30 archives of 30 days by default.
 * @property compression `none`, `gzip` or `gzip:<level>`; `null` for `gzip`.
 * @property durability when written data is made durable: `each-batch`, `on-close` or a duration; `null` for `each-
 * batch`.
 * @property lock `exclusive` or `none`; `null` for `exclusive`.
 * @property lockTimeout the longest wait for the lock, or `null` for 5 seconds.
 * @property maxWrite the most bytes collected before they are appended, or `null` for 1 MiB.
 * @property level the lowest level the sink writes, or `null` for `trace`, so the loggers decide.
 * @property format how the sink encodes records, or `null` for plain text.
 * @property overflow what happens to a record when the queue is full: `drop-oldest`, `drop-newest` or
 * `block:<duration>`; `null` for `drop-oldest`.
 * @property capacity the most records waiting, or `null` for 8 192.
 * @property maxBatch the most records written at once, or `null` for 512.
 * @property markers the markers of which a record must carry one, such as `AUDIT`; empty for every record.
 * @property isExclusive whether only loggers that name the sink write to it.
 * @property fallback the name of the sink that takes the batches this sink failed to write, or `null` for none.
 * @property integrity the integrity chain that seals every line, or `null` for none.
 * @since 2.0.0
 */
@Serializable
@SerialName("file")
public class FileSinkSettings(
    public val path: String = "",
    public val rotation: RotationSettings = RotationSettings(),
    public val retention: RetentionSettings = RetentionSettings(),
    @Serializable(with = CompressionSerializer::class)
    public val compression: LogCompression? = null,
    @Serializable(with = DurabilitySerializer::class)
    public val durability: Durability? = null,
    @Serializable(with = LockSerializer::class)
    public val lock: LockMode? = null,
    @Serializable(with = DurationSerializer::class)
    public val lockTimeout: Duration? = null,
    @Serializable(with = DataSizeSerializer::class)
    public val maxWrite: DataSize? = null,
    @Serializable(with = LevelSerializer::class)
    public override val level: LogLevel? = null,
    public override val format: FormatSettings? = null,
    @Serializable(with = OverflowSerializer::class)
    public override val overflow: LogOverflow? = null,
    public override val capacity: Int? = null,
    public override val maxBatch: Int? = null,
    public override val markers: List<String> = emptyList(),
    @SerialName("exclusive")
    public override val isExclusive: Boolean = false,
    public override val fallback: String? = null,
    public override val integrity: IntegritySettings? = null,
) : SinkSettings() {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "path" to path,
            "rotation" to rotation,
            "retention" to retention,
            "compression" to compression,
            "durability" to durability,
            "lock" to lock,
            "lockTimeout" to lockTimeout,
            "maxWrite" to maxWrite,
            "level" to level,
            "format" to format,
            "overflow" to overflow,
            "capacity" to capacity,
            "maxBatch" to maxBatch,
            "markers" to markers,
            "isExclusive" to isExclusive,
            "fallback" to fallback,
            "integrity" to integrity,
        )

    /**
     * Checks the path, the rotation and the options every sink shares.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        if (Path.parseOrNull(path)?.name == null) {
            fail(property = ::path, message = INVALID_PATH, code = SettingsViolationCodes.INVALID_PATH)
        }
        nested(::rotation, rotation)
        checkSink(this@FileSinkSettings)
    }

    /**
     * Compares by value: two [FileSinkSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [FileSinkSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is FileSinkSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "FileSinkSettings", facts = facts)
}
