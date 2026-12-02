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

import com.davils.katalog.core.provider.AppendChannel
import com.davils.katalog.core.provider.ProviderResult
import kotlinx.io.bytestring.ByteString

class FaultyChannel(
    private val channel: AppendChannel,
    private val disk: FaultyDisk,
    private val path: String,
) : AppendChannel by channel {
    override suspend fun append(bytes: ByteString): ProviderResult<Unit> {
        disk.appends++
        val isFailing = disk.isAppendFailing || disk.failingAppendsOf?.let { suffix -> path.endsWith(suffix) } == true
        if (disk.isAppendCut) channel.append(bytes.substring(startIndex = 0, endIndex = bytes.size / 2))
        if (isFailing || disk.isAppendCut) return ProviderResult.Failure(FaultyDisk.BROKEN)
        return channel.append(bytes)
    }

    override suspend fun close(): ProviderResult<Unit> {
        val closed = channel.close()
        if (disk.isCloseFailing) return ProviderResult.Failure(FaultyDisk.BROKEN)
        return closed
    }

    override suspend fun flush(): ProviderResult<Unit> {
        disk.flushes++
        if (disk.isFlushFailing) return ProviderResult.Failure(FaultyDisk.BROKEN)
        return channel.flush()
    }
}
