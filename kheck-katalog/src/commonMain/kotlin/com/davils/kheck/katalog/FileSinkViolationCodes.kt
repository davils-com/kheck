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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The codes of the violations a configuration of a file sink reports, all below `kheck.katalog`.
 *
 * Codes are a contract: once released, a code keeps its meaning.
 *
 * @since 2.0.0
 */
public object FileSinkViolationCodes {
    /**
     * The path names no file: it is the root of a mount or an entry inside an archive.
     *
     * @since 2.0.0
     */
    public val NO_FILE: ViolationCode = code("no-file")

    /**
     * The scheme of the path is not mounted in the file system.
     *
     * @since 2.0.0
     */
    public val NOT_MOUNTED: ViolationCode = code("not-mounted")

    /**
     * The mount is read-only or its provider cannot do what the sink needs: append, move for a rotation, or lock for
     * [LockMode.Exclusive].
     *
     * @since 2.0.0
     */
    public val UNSUPPORTED_MOUNT: ViolationCode = code("unsupported-mount")

    /**
     * The size of a rotation and the size of a write together exceed the greatest file of the mount.
     *
     * @since 2.0.0
     */
    public val FILE_SIZE_LIMIT: ViolationCode = code("file-size-limit")

    /**
     * Nothing rotates by size, so the log grows until the mount refuses it; a warning.
     *
     * @since 2.0.0
     */
    public val UNBOUNDED_FILE: ViolationCode = code("unbounded-file")

    /**
     * The level of gzip lies outside 1 to 9.
     *
     * @since 2.0.0
     */
    public val INVALID_COMPRESSION: ViolationCode = code("invalid-compression")

    /**
     * The lock timeout is not positive or longer than the longest timeout of katalog.
     *
     * @since 2.0.0
     */
    public val INVALID_TIMEOUT: ViolationCode = code("invalid-timeout")

    /**
     * The interval of [Durability.Interval] is not positive or longer than one hour.
     *
     * @since 2.0.0
     */
    public val INVALID_DURABILITY: ViolationCode = code("invalid-durability")

    /**
     * A size is out of range: the size of a write is not positive or above 64 MiB, or the size of a rotation is
     * below 1 KiB.
     *
     * @since 2.0.0
     */
    public val INVALID_SIZE: ViolationCode = code("invalid-size")

    /**
     * A limit of the retention is out of range: a negative count of files or an age that is not positive.
     *
     * @since 2.0.0
     */
    public val INVALID_RETENTION: ViolationCode = code("invalid-retention")

    private fun code(name: String): ViolationCode = ViolationCode("kheck.katalog.$name")
}
