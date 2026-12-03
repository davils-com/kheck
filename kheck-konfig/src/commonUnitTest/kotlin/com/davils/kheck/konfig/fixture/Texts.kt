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

fun linesOf(vararg lines: String): String = lines.joinToString(separator = LINE_BREAK, postfix = LINE_BREAK)

private const val LINE_BREAK: String = "\n"

val FULL: String = linesOf(
    "level: info",
    "loggers:",
    "  com.example.inventory:",
    "    level: debug",
    "    additive: false",
    "    caller: true",
    "    sinks: [audit]",
    "masking:",
    "  defaults: true",
    "  keys: [password, token]",
    "  rules: [personal-data, jwt]",
    "  mask: hash",
    $$"  hashKey: ${env:LOG_HASH_KEY}",
    "sampling:",
    "  rate: 0.5",
    "  alwaysFrom: warn",
    "  deduplication:",
    "    window: 30s",
    "    maxEntries: 100",
    "  limit:",
    "    records: 1000",
    "    per: 1s",
    "    key: logger",
    "intake:",
    "  capacity: 4096",
    "  overflow: drop-newest",
    "enrichment:",
    "  fields:",
    "    service: inventory",
    "  hostname: true",
    "  processId: true",
    "  user: true",
    "sinks:",
    "  console:",
    "    type: console",
    "    target: stderr",
    "    level: warn",
    "    format:",
    "      type: json",
    "      layout: ecs",
    "  audit:",
    "    type: file",
    "    path: logs://app/audit.log",
    "    exclusive: true",
    "    markers: [AUDIT]",
    "    fallback: console",
    "    capacity: 1024",
    "    maxBatch: 64",
    "    overflow: block:100ms",
    "    format:",
    "      type: plain",
    "      colors: never",
    "      zone: UTC",
    "    rotation:",
    "      maxSize: 32 MiB",
    "      interval: hourly",
    "      zone: UTC",
    "      onStart: true",
    "    retention:",
    "      maxFiles: 90",
    "      maxAge: 90d",
    "      maxTotalSize: 2 GiB",
    "    compression: gzip:9",
    "    durability: each-batch",
    "    lock: exclusive",
    "    lockTimeout: 2s",
    "    maxWrite: 512 KiB",
    "    integrity:",
    $$"      key: ${env:LOG_CHAIN_KEY}",
    "      algorithm: hmac-sha512",
)
