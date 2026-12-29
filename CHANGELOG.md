# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 3.0.1 - 2026-12-29

### Changed

- **kheck builds on Kore 3.5.0, konfetti 2.1.2, kollect 3.1.0, kontinuity 3.1.0, Knot 4.0.1, katalog 2.0.2, konfig
  2.2.0, krypt 2.1.1, kotlinx-datetime 0.9.1, Kreate 5.12.2 and the pipeline of kotlin-workflow 2.2.0.**
- A build of main and a release no longer wait for a macOS runner, and every target is published from Linux. develop
  still tests on macOS when a runner is free.
- The build no longer reviews the three ISO standards kheck names. ISO closed the public catalog the audit of the
  standards reads, so it could not finish. How kheck checks account and card numbers and writes timestamps is unchanged.

### Fixed

- **`kheck-bom` manages the `-jvm` artifact of every multiplatform module**, such as `com.davils:kheck-core-jvm`, so a
  Maven build that imports it needs no version of its own for them.
- The tests of WebAssembly name what fails. Kotest did not wait for the promise of `runTest` there, so every common test
  counted as passed, and a failed assertion only showed up as an unhandled rejection without the name of its test
  ([#1](https://github.com/davils-com/kheck/issues/1)).

## 3.0.0 - 2026-12-16

kheck implements the logging API of Kore and runs on Kotlin/Native: `kheck-api` is gone in favour of `kore-kheck`
3.4.1, and `kheck-core`, `kheck-katalog`, `kheck-konfig` and `kheck-testing` gain the targets `linuxX64`,
`macosArm64` and `mingwX64`. Built with Kotlin 2.5.0, Kreate 5.12.0 and Gradle 9.9.4 on Kore 3.4.1, Knot 4.0.0,
konfetti 2.1.1, kollect 3.0.0, kontinuity 3.0.0, katalog 2.0.0, konfig 2.0.0 and krypt 2.0.0.

### Removed

- **`kheck-api` is gone; kheck implements `kore-kheck` of Kore.** The logger, its levels and names and the typed
  records moved to Kore 3.2.0 unchanged in shape, so the libraries of Davils log without depending on kheck.
  `kheck-core` brings `com.davils:kore-kheck` as an API dependency. Replace the dependency on `com.davils:kheck-api`
  with `com.davils:kore-kheck` in a library that only logs, and change the imports:

  | kheck 2.x | kheck 3.0.0 |
  |---|---|
  | `com.davils.kheck.api.Logger`, `LogLevel`, `LoggerName`, `Limits` | `com.davils.kore.kheck.Logger`, `LogLevel`, `LoggerName`, `Limits` |
  | `com.davils.kheck.api.log`, `trace`, `debug`, `info`, `warn`, `error` | `com.davils.kore.kheck.log`, `trace`, `debug`, `info`, `warn`, `error` |
  | `com.davils.kheck.api.record.LogEvent`, `LogEventBuilder`, `LogFieldsBuilder`, `LogMarker`, `LogValue` | `com.davils.kore.kheck.record.LogEvent`, `LogEventBuilder`, `LogFieldsBuilder`, `LogMarker`, `LogValue` |
  | `com.davils.kheck.api.internal.orderedCopy` | `com.davils.kore.core.collection.orderedCopy` of `kore-core` |

  Every public signature of kheck that named a type of `kheck-api`, such as `Logging.logger`, `LogRecord`,
  `LoggingBuilder.level` and `EnrichmentBuilder`, now names the same type of `kore-kheck`, so code compiled against
  kheck 2.x has to be compiled again.

### Added

- **Kotlin/Native.** `kheck-core`, `kheck-katalog`, `kheck-konfig` and `kheck-testing` are published for `linuxX64`,
  `macosArm64` and `mingwX64`. The console writes to `stdout` and `stderr` of the C library and detects a terminal;
  callers and the frames of a cause are read from the stack trace of Kotlin/Native, with file and line where the
  binary has debug information; `LogOverflow.Block` blocks the caller as on the JVM; the hash mask and the integrity
  chains run on OpenSSL 3 through krypt. `kheck-katalog` writes and verifies gzip archives with the zlib of the
  platform, with the same gzip header as on the JVM. The context of a coroutine does not reach a call of a logger, as on
  WebAssembly. The README lists every difference between the targets.

### Changed

- **Records follow the rules of `kore-kheck`.** An event keeps at most `Limits.MAX_VALUES` (8 192) values in total;
  the first value of a repeated field name is kept and the later one counted; a list or group at `Limits.MAX_DEPTH`
  is kept and only a deeper one is cut; `omitted` stops at `Int.MAX_VALUE`; two events are equal only with the same
  cause, compared by identity; `toString` escapes the names of fields, markers and causes; and
  `LogValue.Decimal.toString` writes the shortest form of the JVM on every target.
- **Foreign code runs in `isolated` of Kore,** which replaced `contained` in Kore 3.0.0: a filter, a listener, a
  health rule or a format that throws a `CancellationException` of its own counts as failed instead of cancelling
  the logging.
- **Built on Kore 3.4.1, Knot 4.0.0, konfetti 2.1.1, kollect 3.0.0, kontinuity 3.0.0, katalog 2.0.0, konfig 2.0.0,
  krypt 2.0.0, Kotlin 2.5.0, Kreate 5.12.0 and Gradle 9.9.4.** The algorithms of the hash mask and the integrity
  chains stay HMAC-SHA-256 by default; the new defaults of the policies of krypt 2.0.0 do not change them.

## 2.0.0 - 2026-12-03

kheck writes logs to files and reads its configuration from a file: two new modules build on
[katalog](https://github.com/davils-com/katalog) 1.1.0 and [konfig](https://github.com/davils-com/konfig) 1.0.1, and
the binding of knot moves into the core. Built with Kreate 5.6.3 and Gradle 9.9.3 on Kore 2.5.2, Knot 2.0.0,
konfetti 1.1.3, kollect 1.1.2, kontinuity 1.2.1 and krypt 1.2.1.

### Removed

- **`kheck-knot` is gone; its functions are part of `kheck-core`.** `logging(...)` on a shutdown plan of knot,
  `Shutdown.adopt` and `Logging.failureSink()` now live in `com.davils.kheck.core.lifecycle`, unchanged. Replace the
  dependency on `com.davils:kheck-knot` with `kheck-core`, which brings `knot-shutdown` and `knot-failure`, and the
  imports of `com.davils.kheck.knot` with `com.davils.kheck.core.lifecycle`.

### Added

- **`kheck-katalog`**: `file(fileSystem, path) { }` writes a log through a file system of katalog, on the local disk of
  the JVM and in the origin private file system of a browser. Rotation by size and by the hour or the day into dated
  archives, retention by count, age and total size, gzip of archives, durability after every batch by default, an
  exclusive lock against a second writer, recovery of archives a crash left uncompressed, logs with a cut line or a
  chain that does not match them set aside into an archive, integrity chains stored as `<file>.chain` and carried
  across rotations and restarts, `FileSystem.verifyLog` with a limit on what it reads and inflates, and
  `fileLogging(logging, fileSystem)`, which closes the logging before the file system on a shutdown of knot.
- **`kheck-konfig`**: the whole logging with its console and file sinks from the configuration `logging` of konfig, as
  `LoggingSettings`. Unknown keys and secrets written as plain text are refused, every section is checked with the
  place of each problem, keys come from references such as `${env:…}`, the environment overrides the file, and
  `ConfigStore.logging(...)` starts strictly and follows every change, keeping the running logging when a change is
  refused. A change of the intake waits for a restart.
- **`LogSink.anchor()`**: a sink that stores its integrity chain names the seal it goes on from, which wins over the
  anchor of `integrity { anchor { } }`.
- **`ChainLines.parse` and `ChainLine`**: read a line of a stored integrity chain.

### Changed

- **Built on Knot 2.0.0, Kore 2.5.2, konfetti 1.1.3, kollect 1.1.2, kontinuity 1.2.1, krypt 1.2.1, Kreate 5.6.3 and
  Gradle 9.9.3.**
- **Clean inspections.** The code and the tests of every module pass the inspections of IntelliJ without a warning;
  the behaviour of kheck is unchanged.
- **The reviews of ECMA-48 and RFC 8259 are current.** The page of ECMA-48 changed its markup again and still names
  the 5th edition of June 1991; erratum 9095 of RFC 8259 touches only the media type registration, not the JSON kheck
  writes.

## 1.0.3 - 2026-11-27

### Fixed

- **The release is complete.** The repository timed out while 1.0.2 was published and then refused to take its
  artifacts again, so 1.0.2 exists only in part; use 1.0.3, which carries everything listed under 1.0.2.

## 1.0.2 - 2026-11-27

### Changed

- **`processId()` of `enrich { }` reads the id of the process from the host of Knot 1.3.0**, instead of a copy of its
  own; under Node.js, Deno and Bun it now adds the id as well, and in a browser or a web worker still nothing.
- **Built with Knot 1.3.0.**

## 1.0.1 - 2026-11-27

### Changed

- **The review of ECMA-48 is current.** The page of the standard changed its markup; it still names the 5th edition of
  June 1991, so nothing changes for kheck.

## 1.0.0 - 2026-11-27

The pipeline of 1.0.0 stopped at the standards audit and published nothing; 1.0.1 is the first release of kheck.

The first version of kheck: the logging library of Davils as an open source library under the Apache License 2.0, for
Kotlin on the JVM and on `wasmJs`, built with Kreate 5.5.2 and Gradle 9.9.2 on Kore 2.5.0, konfetti 1.1.0, kollect
1.1.0, kontinuity 1.2.0, krypt 1.2.0 and Knot 1.2.0 and published to `https://repo.davils.com`. The code comes from the
logging of an internal Davils project and builds on the Davils libraries that replace its common modules: kontinuity for
the resilience of sinks, krypt for keys and MACs, knot for the environment, the platform and the shutdown, konfetti for
events and kollect for meters and health. kheck writes no file: a sink of the application decides where records go.

### Added

- **The build** with Kreate: one convention plugin per concern, strict locking and verification, Detekt over main
  and test sources, Kover at 97 %, the API and semver check, Trivy, the standards audit and the assurance gate.
- **The API** in `kheck-api`: `Logger`, `LogLevel`, `LoggerName`, typed events with fields, groups, markers, causes
  and secrets that hold no value, and limits that leave out and count what does not fit.
- **The engine** in `kheck-core`: a bounded intake, routing through a hierarchy of loggers with additive sinks,
  overrides of levels at runtime, reconfiguration, filters, enrichment, the log context of coroutines through
  `withLogContext` and `logContext`, masking of sensitive names and patterns with full, partial, fixed, removing and
  hashing masks, deterministic sampling, deduplication and rate limits, and callers located on the JVM. A rate limit
  per key is a keyed rate limiter of kontinuity with a token bucket per key, which refuses the records of a new key
  while every counted key is in use, so a flood of keys cannot lift it; the routes of loggers are kept in a cache of
  kontinuity.
- **Layouts**: the plain layout with segments, frames, affixes, stack traces and the themes `Default`, `Monochrome`,
  `Muted` and `HighContrast` in ANSI colors from 16 colors to true color, changed through `PlainTheme.derived { }`,
  and JSON layouts for kheck, the Elastic Common Schema, Logstash and OpenTelemetry; every foreign text escaped where
  it is written.
- **Sinks**: the console with the detection of colors, sinks of the application through `LogSink` and the extension
  point `LoggingBuilder.register`, bounded queues with overflow policies, batches and fallbacks.
- **Resilience of sinks** with kontinuity: `stages(...)` on every sink takes retries, circuit breakers, time limiters
  or a whole policy; a refusal of a stage, such as an open circuit breaker, hands the batch to the fallback and counts
  it as `rejected`. A time limiter also bounds opening, flushing and closing. A stage given to two sinks is refused
  with `SHARED_STAGE`.
- **Integrity chains** without a file system: `integrity { key; algorithm; anchor { } }` on a sink seals every line
  with a `LogSeal` in `LogLine.seal`, chained by HMAC over the previous seal and the line. `IntegrityChain.verify`
  proves a log intact or names the first tampered line, from lines with seals or from a log and the lines of
  `ChainLines`.
- **Cryptography of krypt**: `LoggingBuilder.crypto` with the modern policy by default, the hash mask keyed by a
  `SecretKey` of krypt in `MaskingBuilder.hashKey` with `MaskingBuilder.algorithm`, such as HMAC-SHA-384 for CNSA 2.0.
  A configuration whose algorithm the policy refuses is refused with `CRYPTO_REFUSED`.
- **Environment of knot**: `LoggingBuilder.environment` and `ConsoleSinkBuilder.environment` are environments of knot;
  the host system comes from knot, which finds Windows under Node.js as well.
- **Statistics, health and events**: statistics per sink with the circuit state, health rules with the codes of
  kollect, `LoggingEvent` as a konfetti event published by `events(bus)` on `LoggingEvent.TOPIC` without waiting.
- **Meters and health of kollect**: `Logging.bindTo(registry, labels)` declares the statistics as meters with a timer
  of the writes of every sink, and `Logging.healthIndicator()` reports the health with its reason codes.
- **Bounded closing**: `Logging.close(timeout)` returns a `Closure` and cancels sinks that hang, counting the records
  that were still waiting; `Logging.flush(timeout)` tells whether the flush ended in time.
- **Bridges**: the SLF4J 2 provider with MDC, markers and key value pairs, and the bridge of `java.util.logging`.
- **`kheck-knot`**: `logging(...)` on a shutdown plan of knot closes the logging as the last task, `Shutdown.adopt`
  joins a running shutdown, and `Logging.failureSink()` writes the unexpected failures of knot as error records.
- **Test support** in `kheck-testing`, with `LogSinkContract`, which checks a sink against the contract of `LogSink`.
- **`kheck-benchmark`**, never published: JMH benchmarks of the disabled call, the pipeline with the hash mask and the
  integrity chain, and the verification of a chain.
