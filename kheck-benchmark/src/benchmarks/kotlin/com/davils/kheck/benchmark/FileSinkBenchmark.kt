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

package com.davils.kheck.benchmark

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.fileSystem
import com.davils.katalog.core.memory.memory
import com.davils.katalog.core.memory.memoryProvider
import com.davils.katalog.core.path.Path
import com.davils.katalog.core.path.Scheme
import com.davils.kheck.katalog.Durability
import com.davils.kheck.katalog.file
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.info
import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.Param
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State
import kotlinx.benchmark.TearDown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.time.Duration.Companion.seconds

/**
 * Measures a batch of records through a file sink into a file system of katalog in memory, for every durability, and
 * sealed in an integrity chain.
 *
 * @since 2.0.0
 */
@State(Scope.Benchmark)
class FileSinkBenchmark {
    /**
     * When the sink makes its writes durable: `each-batch`, `interval`, `on-close` or `sealed`, which is `each-batch`
     * with an integrity chain.
     *
     * @since 2.0.0
     */
    @Param("each-batch", "interval", "on-close", "sealed")
    var mode: String = EACH_BATCH

    private val scope = CoroutineScope(SupervisorJob())
    private var files: FileSystem? = null
    private var bench: Bench? = null
    private var logger: Logger? = null

    /**
     * Mounts a file system in memory and starts a logging with a file sink for the mode.
     *
     * @since 2.0.0
     */
    @Setup
    fun prepare() {
        val mounted = runBlocking {
            fileSystem(scope) { mount(Scheme.of("logs")) { memory(memoryProvider { maxTotalBytes = MAX_BYTES }) } }
        }
        val created = Bench {
            file(mounted, Path.parse("logs://benchmark.log")) {
                durability = durabilityOf(mode)
                if (mode == SEALED) integrity { key = benchmarkKey() }
            }
        }
        files = mounted
        bench = created
        logger = created.logging.logger("com.example.Benchmark")
    }

    /**
     * Closes the logging and the file system.
     *
     * @since 2.0.0
     */
    @TearDown
    fun release() {
        bench?.closed()
        runBlocking { files?.close() }
        scope.cancel()
    }

    /**
     * Logs a batch of records and waits until the sink wrote them.
     *
     * @since 2.0.0
     */
    @Benchmark
    fun batch() {
        val target = logger ?: return
        val running = bench ?: return
        repeat(BATCH) { index -> target.info { "request $index served" } }
        runBlocking { running.logging.flush() }
    }

    private companion object {
        private const val EACH_BATCH: String = "each-batch"
        private const val INTERVAL: String = "interval"
        private const val ON_CLOSE: String = "on-close"
        private const val SEALED: String = "sealed"
        private const val BATCH: Int = 100
        private const val MAX_BYTES: Long = 1L shl 30

        private val durabilities: Map<String, Durability> = mapOf(
            EACH_BATCH to Durability.EachBatch,
            INTERVAL to Durability.Interval(1.seconds),
            ON_CLOSE to Durability.OnClose,
            SEALED to Durability.EachBatch,
        )

        private fun durabilityOf(mode: String): Durability = durabilities.getValue(mode)
    }
}
