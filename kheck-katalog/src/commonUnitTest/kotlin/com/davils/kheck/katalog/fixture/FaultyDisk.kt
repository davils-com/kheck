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

package com.davils.kheck.katalog.fixture

import com.davils.katalog.core.file.FileAttributes
import com.davils.katalog.core.file.FileFailure
import com.davils.katalog.core.memory.MemoryProvider
import com.davils.katalog.core.path.RelativePath
import com.davils.katalog.core.provider.AppendChannel
import com.davils.katalog.core.provider.AppendableProvider
import com.davils.katalog.core.provider.DirectoryEntry
import com.davils.katalog.core.provider.LockableProvider
import com.davils.katalog.core.provider.MovableProvider
import com.davils.katalog.core.provider.ProviderLock
import com.davils.katalog.core.provider.ProviderResult
import com.davils.katalog.core.provider.map
import kotlin.time.Duration

class FaultyDisk(val memory: MemoryProvider) : AppendableProvider by memory, MovableProvider, LockableProvider {
    var isAppendFailing: Boolean = false
    var isAppendCut: Boolean = false
    var isFlushFailing: Boolean = false
    var failingAppendsOf: String? = null
    var isMoveFailing: Boolean = false
    var isListFailing: Boolean = false
    var isCloseFailing: Boolean = false
    var appends: Int = 0
    var flushes: Int = 0

    override suspend fun openAppend(path: RelativePath): ProviderResult<AppendChannel> =
        memory.openAppend(path).map { channel -> FaultyChannel(channel = channel, disk = this, path = path.toString()) }

    override suspend fun move(
        source: RelativePath,
        target: RelativePath,
        isOverwriting: Boolean,
    ): ProviderResult<FileAttributes> {
        if (isMoveFailing) return ProviderResult.Failure(BROKEN)
        return memory.move(source = source, target = target, isOverwriting = isOverwriting)
    }

    override suspend fun list(path: RelativePath): ProviderResult<List<DirectoryEntry>> {
        if (isListFailing) return ProviderResult.Failure(BROKEN)
        return memory.list(path)
    }

    override suspend fun lock(path: RelativePath, isShared: Boolean, timeout: Duration): ProviderResult<ProviderLock> =
        memory.lock(path = path, isShared = isShared, timeout = timeout)

    companion object {
        val BROKEN: FileFailure = FileFailure.Unavailable("broken disk")
    }
}
