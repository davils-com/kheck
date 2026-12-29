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

package com.davils.kheck.konfig.fixture

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.fileSystem
import com.davils.katalog.core.memory.MemoryProvider
import com.davils.katalog.core.memory.memory
import com.davils.katalog.core.memory.memoryProvider
import com.davils.katalog.core.path.Scheme
import com.davils.knot.environment.environment
import com.davils.konfig.core.secret.environmentSecrets
import com.davils.konfig.store.ConfigStore
import com.davils.konfig.store.configStore
import com.davils.konfig.store.storage.ConfigStorage
import com.davils.konfig.testing.storage.seededMemoryStorage
import com.davils.kore.testing.TestClock
import io.kotest.core.test.TestScope
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler

const val CHAIN_KEY: String = "chain-key-0123456789"
const val HASH_KEY: String = "hash-key-0123456789"
const val FILE_NAME: String = "logging.yaml"

val SECRETS: Map<String, String> = mapOf("LOG_CHAIN_KEY" to CHAIN_KEY, "LOG_HASH_KEY" to HASH_KEY)

suspend fun storageOf(text: String?): ConfigStorage = seededMemoryStorage {
    text?.let { found -> config(name = FILE_NAME, text = found) }
}

fun storeOf(scope: TestScope, storage: ConfigStorage, variables: Map<String, String> = emptyMap()): ConfigStore {
    val environment = environment { variables(SECRETS + variables) }
    return configStore(scope.backgroundScope) {
        this.storage = storage
        this.environment = environment
        clock = TestClock()
        isWatching = false
        secrets { resolver(environmentSecrets(environment)) }
    }
}

suspend fun filesOf(scope: TestScope, provider: MemoryProvider = memoryProvider()): FileSystem =
    fileSystem(scope.backgroundScope) {
        timeSource = scope.testScheduler.timeSource
        mount(Scheme.of("logs")) { memory(provider) }
    }
