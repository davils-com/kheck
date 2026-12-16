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

@file:OptIn(ExperimentalAtomicApi::class)

package com.davils.kheck.core.engine.telemetry

import com.davils.kheck.core.statistics.SinkStatistics
import com.davils.kontinuity.circuitbreaker.CircuitState
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.minusAssign
import kotlin.concurrent.atomics.plusAssign
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds

internal class SinkTally {
    private val written = AtomicLong(0L)
    private val failed = AtomicLong(0L)
    private val dropped = AtomicLong(0L)
    private val queued = AtomicLong(0L)
    private val batches = AtomicLong(0L)
    private val writeNanos = AtomicLong(0L)
    private val maxWriteNanos = AtomicLong(0L)
    private val failing = AtomicBoolean(false)
    private val rejected = AtomicLong(0L)
    private val circuits = AtomicReference<() -> CircuitState?> { null }

    val droppedCount: Long get() = dropped.load()

    fun enqueued() {
        queued += 1L
    }

    fun dequeued(count: Int) {
        queued -= count.toLong()
    }

    fun dropped() {
        dropped += 1L
    }

    fun displaced() {
        dequeued(1)
        dropped()
    }

    fun written(lines: Int, elapsed: Duration) {
        val nanos = elapsed.inWholeNanoseconds
        written += lines.toLong()
        batches += 1L
        writeNanos += nanos
        raiseMax(nanos)
    }

    fun failed(lines: Int) {
        failed += lines.toLong()
    }

    fun rejected(lines: Int) {
        rejected += lines.toLong()
    }

    fun observe(circuit: () -> CircuitState?) {
        circuits.store(circuit)
    }

    fun failing(isFailing: Boolean): Boolean = failing.exchange(isFailing) != isFailing

    fun snapshot(): SinkStatistics = SinkStatistics(
        written = written.load(),
        failed = failed.load(),
        dropped = dropped.load(),
        queued = queued.load(),
        batches = batches.load(),
        writeTime = writeNanos.load().nanoseconds,
        maxWriteTime = maxWriteNanos.load().nanoseconds,
        isFailing = failing.load(),
        rejected = rejected.load(),
        circuit = circuits.load().invoke(),
    )

    private fun raiseMax(nanos: Long) {
        while (true) {
            val current = maxWriteNanos.load()
            if (nanos <= current) return
            if (maxWriteNanos.compareAndSet(expectedValue = current, newValue = nanos)) return
        }
    }
}
