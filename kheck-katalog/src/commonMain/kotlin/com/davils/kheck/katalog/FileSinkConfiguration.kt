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
import com.davils.katalog.core.limit.FileSystemLimits
import com.davils.katalog.core.mount.Mount
import com.davils.katalog.core.path.Path
import com.davils.katalog.core.provider.ProviderCapability
import com.davils.kheck.core.diagnostics.LogDiagnostics
import com.davils.kheck.core.sink.LogSinkConfiguration
import com.davils.kheck.core.sink.LogSinkOptions
import com.davils.kheck.katalog.retention.RetentionConfiguration
import com.davils.kheck.katalog.rotation.RotationConfiguration
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.mebibytes
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Clock
import kotlin.time.Duration

/**
 * The configuration of a file sink, as [FileSinkBuilder] describes it.
 *
 * @property options the options every sink shares.
 * @param builder the builder the values come from.
 * @since 2.0.0
 */
public class FileSinkConfiguration internal constructor(
    override val options: LogSinkOptions,
    builder: FileSinkBuilder,
) : LogSinkConfiguration {
    /**
     * The file system of katalog the sink writes to; it stays the application's.
     *
     * @since 2.0.0
     */
    public val fileSystem: FileSystem = builder.fileSystem

    /**
     * The active log.
     *
     * @since 2.0.0
     */
    public val path: Path = builder.path

    /**
     * When the log rotates.
     *
     * @since 2.0.0
     */
    public val rotation: RotationConfiguration = builder.rotationOrDefault()

    /**
     * Which archives are kept.
     *
     * @since 2.0.0
     */
    public val retention: RetentionConfiguration = builder.retentionOrDefault()

    /**
     * How archives are compressed.
     *
     * @since 2.0.0
     */
    public val compression: LogCompression = builder.compression

    /**
     * When written data is made durable.
     *
     * @since 2.0.0
     */
    public val durability: Durability = builder.durability

    /**
     * Whether the sink locks the log.
     *
     * @since 2.0.0
     */
    public val lock: LockMode = builder.lock

    /**
     * The longest wait for the lock.
     *
     * @since 2.0.0
     */
    public val lockTimeout: Duration = builder.lockTimeout

    /**
     * The most bytes the sink collects before it appends them.
     *
     * @since 2.0.0
     */
    public val maxWrite: DataSize = builder.maxWrite

    /**
     * The clock of the periods, the names of archives and the retention.
     *
     * @since 2.0.0
     */
    public val clock: Clock = builder.clock
    internal val diagnostics: LogDiagnostics = builder.diagnostics

    /**
     * Checks the options, the path and its mount, the sizes, the compression, the durability and the lock timeout.
     *
     * The mount must be attached when the configuration is checked: a file sink is refused for a scheme that is not
     * mounted, for a read-only mount and for a provider that cannot append, move for a rotation or lock for
     * [LockMode.Exclusive], so a misconfigured log fails when the logging starts and not at its first record.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        with(options) { validate() }
        checkPath()
        checkSizes()
        checkCompression()
        checkDurability()
        checkTimeout()
    }

    /**
     * Shows the path and the settings, never the file system or the key of a chain.
     *
     * @return the configuration as text.
     * @since 2.0.0
     */
    override fun toString(): String =
        "FileSinkConfiguration(path=$path, rotation=$rotation, retention=$retention, compression=$compression, " +
            "durability=$durability, lock=$lock, lockTimeout=$lockTimeout, maxWrite=$maxWrite, options=$options)"

    private fun ValidationScope.checkPath() {
        val isFile = !path.isArchiveEntry && path.name != null
        if (!isFile) {
            fail(property = ::path, message = "must name a file, but is $path", code = FileSinkViolationCodes.NO_FILE)
            return
        }
        val mount = fileSystem.mount(path.scheme)
        if (mount == null) {
            fail(
                property = ::path,
                message = "lies in the scheme ${path.scheme}, which is not mounted",
                code = FileSinkViolationCodes.NOT_MOUNTED,
            )
            return
        }
        checkMount(mount)
    }

    private fun ValidationScope.checkMount(mount: Mount) {
        val capabilities = mount.capabilities
        val isRotating = rotation.maxSize != null || rotation.interval != null
        val missing = listOfNotNull(
            "writing".takeIf { mount.isReadOnly },
            "appending".takeUnless { ProviderCapability.Append in capabilities },
            "moving".takeIf { isRotating && ProviderCapability.Move !in capabilities },
            "locking".takeIf { lock == LockMode.Exclusive && ProviderCapability.Lock !in capabilities },
        )
        if (missing.isNotEmpty()) {
            fail(
                property = ::path,
                message = "lies in the mount ${mount.scheme}, which does not allow ${missing.joinToString()}",
                code = FileSinkViolationCodes.UNSUPPORTED_MOUNT,
            )
        }
        val maxSize = rotation.maxSize ?: return
        val limit = mount.limits.maxFileSize
        if (maxSize.bytes + maxWrite.bytes > limit) {
            fail(
                property = ::rotation,
                message = "the rotation size $maxSize and the write size $maxWrite exceed the file size limit of " +
                    "$limit bytes of the mount ${mount.scheme}",
                code = FileSinkViolationCodes.FILE_SIZE_LIMIT,
            )
        }
    }

    private fun ValidationScope.checkSizes() {
        val isWriteInRange = maxWrite.bytes in 1..MAX_WRITE.bytes
        if (!isWriteInRange) {
            fail(
                property = ::maxWrite,
                message = "must lie between 1 B and $MAX_WRITE, but is $maxWrite",
                code = FileSinkViolationCodes.INVALID_SIZE,
            )
        }
        if (rotation.maxSize == null) {
            warn(
                property = ::rotation,
                message = "rotates by no size, so the log grows until the mount refuses it",
                code = FileSinkViolationCodes.UNBOUNDED_FILE,
            )
        }
    }

    private fun ValidationScope.checkCompression() {
        val gzip = compression as? LogCompression.Gzip ?: return
        val isInRange = gzip.level in LogCompression.Gzip.MIN_LEVEL..LogCompression.Gzip.MAX_LEVEL
        if (!isInRange) {
            fail(
                property = ::compression,
                message = "must have a level between ${LogCompression.Gzip.MIN_LEVEL} and " +
                    "${LogCompression.Gzip.MAX_LEVEL}, but has ${gzip.level}",
                code = FileSinkViolationCodes.INVALID_COMPRESSION,
            )
        }
    }

    private fun ValidationScope.checkDurability() {
        val interval = (durability as? Durability.Interval)?.interval ?: return
        val isInRange = interval.isPositive() && interval <= FileSystemLimits.HARD_TIMEOUT
        if (!isInRange) {
            fail(
                property = ::durability,
                message = "must have a positive interval of at most ${FileSystemLimits.HARD_TIMEOUT}, " +
                    "but has $interval",
                code = FileSinkViolationCodes.INVALID_DURABILITY,
            )
        }
    }

    private fun ValidationScope.checkTimeout() {
        val isInRange = lockTimeout.isPositive() && lockTimeout <= FileSystemLimits.HARD_TIMEOUT
        if (!isInRange) {
            fail(
                property = ::lockTimeout,
                message = "must be positive and at most ${FileSystemLimits.HARD_TIMEOUT}, but is $lockTimeout",
                code = FileSinkViolationCodes.INVALID_TIMEOUT,
            )
        }
    }

    /**
     * The limits of a file sink.
     *
     * @since 2.0.0
     */
    public companion object {
        /**
         * The largest [maxWrite].
         *
         * @since 2.0.0
         */
        public val MAX_WRITE: DataSize = 64.mebibytes
    }
}
