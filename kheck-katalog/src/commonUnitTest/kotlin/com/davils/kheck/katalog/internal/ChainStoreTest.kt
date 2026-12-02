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

package com.davils.kheck.katalog.internal

import com.davils.katalog.core.append.FlushPolicy
import com.davils.kheck.core.integrity.LogSeal
import com.davils.kheck.katalog.FileSinkBuilder
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.chainKey
import com.davils.kheck.katalog.fixture.files
import com.davils.kheck.testing.RecordingDiagnostics
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

private val ORIGIN: LogSeal = LogSeal.origin(MacAlgorithm.HmacSha256)

class ChainStoreTest : FunSpec({
    test("refuses a seal without an anchor or out of step") {
        runTest {
            val disk = Disk()
            val store = storeOf(this, disk)

            shouldThrow<IllegalStateException> { store.sealed(seal = ORIGIN, text = "x\n") }
            store.start(ORIGIN)
            shouldThrow<IllegalStateException> {
                store.sealed(
                    seal = LogSeal(sequence = 2L, mac = ORIGIN.mac),
                    text = "x\n",
                )
            }
        }
    }

    test("writes, flushes and closes nothing it was not given") {
        runTest {
            val disk = Disk()
            val store = storeOf(this, disk)

            disk.memory.directory("app")
            store.appended()
            store.flush()
            store.close()

            disk.memory.exists("app/app.log.chain") shouldBe false
            store.newestArchived().shouldBeNull()
        }
    }
})

private suspend fun storeOf(scope: TestScope, disk: Disk): ChainStore {
    val files = files(scope, disk)
    val builder = FileSinkBuilder(
        fileSystem = files,
        path = ACTIVE,
        clock = disk.clock,
        diagnostics = RecordingDiagnostics(),
    )
    builder.integrity { key = chainKey() }
    val options = checkNotNull(builder.build().options.integrity)
    return ChainStore(
        fileSystem = files,
        naming = ArchiveNaming(ACTIVE),
        options = options,
        policy = FlushPolicy.OnClose,
    )
}
