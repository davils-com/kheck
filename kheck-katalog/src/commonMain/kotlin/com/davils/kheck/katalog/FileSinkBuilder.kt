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

package com.davils.kheck.katalog

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.path.Path
import com.davils.kheck.core.diagnostics.LogDiagnostics
import com.davils.kheck.core.sink.LogSinkBuilder
import com.davils.kheck.katalog.retention.RetentionBuilder
import com.davils.kheck.katalog.retention.RetentionConfiguration
import com.davils.kheck.katalog.rotation.RotationBuilder
import com.davils.kheck.katalog.rotation.RotationConfiguration
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.mebibytes
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Configures a file sink inside `file(fileSystem, path) { }`.
 *
 * Besides the options every sink shares, a file sink has a rotation, a retention, a compression of its archives, a
 * durability, a lock and the size of its writes. Not safe for use from several threads.
 *
 * @param fileSystem the file system of katalog the sink writes to.
 * @param path the active log.
 * @param clock the clock of the logging.
 * @param diagnostics the diagnostics of the logging.
 * @since 2.0.0
 */
@DavilsDsl
public class FileSinkBuilder internal constructor(
    internal val fileSystem: FileSystem,
    internal val path: Path,
    clock: Clock,
    internal val diagnostics: LogDiagnostics,
) : LogSinkBuilder<FileSinkConfiguration>() {
    private var rotation: RotationConfiguration? = null
    private var retention: RetentionConfiguration? = null

    /**
     * Names the sink in a report.
     *
     * @since 2.0.0
     */
    override val subject: String get() = "file sink"

    /**
     * How archives are compressed; [LogCompression.Gzip] at its default level by default.
     *
     * @since 2.0.0
     */
    public var compression: LogCompression = LogCompression.Gzip()

    /**
     * When written data is made durable; [Durability.EachBatch] by default.
     *
     * @since 2.0.0
     */
    public var durability: Durability = Durability.EachBatch

    /**
     * Whether the sink locks the log against a second writer; [LockMode.Exclusive] by default.
     *
     * @since 2.0.0
     */
    public var lock: LockMode = LockMode.Exclusive

    /**
     * The longest wait for the lock when the sink opens, positive and at most one hour; 5 seconds by default.
     *
     * @since 2.0.0
     */
    public var lockTimeout: Duration = DEFAULT_LOCK_TIMEOUT

    /**
     * The most bytes the sink collects before it appends them, from 1 B to 64 MiB; 1 MiB by default. A batch is
     * always appended when it ends, so this bounds only the memory one large batch takes.
     *
     * @since 2.0.0
     */
    public var maxWrite: DataSize = DEFAULT_MAX_WRITE

    /**
     * The clock of the periods, of the names of archives and of the retention; the clock of the logging by default.
     *
     * @since 2.0.0
     */
    public var clock: Clock = clock

    /**
     * Configures the rotation; without it, the log rotates daily and at 32 MiB.
     *
     * @param block configures the rotation.
     * @since 2.0.0
     */
    public fun rotation(block: RotationBuilder.() -> Unit) {
        rotation = nested(RotationBuilder(), ::rotation, block)
    }

    /**
     * Configures the retention; without it, at most 30 archives of at most 30 days are kept.
     *
     * @param block configures the retention.
     * @since 2.0.0
     */
    public fun retention(block: RetentionBuilder.() -> Unit) {
        retention = nested(RetentionBuilder(), ::retention, block)
    }

    /**
     * Creates the configuration.
     *
     * @return the configuration, validated afterwards.
     * @since 2.0.0
     */
    override fun assemble(): FileSinkConfiguration = FileSinkConfiguration(options = options(), builder = this)

    internal fun rotationOrDefault(): RotationConfiguration = rotation ?: RotationBuilder().build()

    internal fun retentionOrDefault(): RetentionConfiguration = retention ?: RetentionBuilder().build()

    /**
     * The defaults of a file sink.
     *
     * @since 2.0.0
     */
    public companion object {
        /**
         * The default of [lockTimeout].
         *
         * @since 2.0.0
         */
        public val DEFAULT_LOCK_TIMEOUT: Duration = 5.seconds

        /**
         * The default of [maxWrite].
         *
         * @since 2.0.0
         */
        public val DEFAULT_MAX_WRITE: DataSize = 1.mebibytes
    }
}
