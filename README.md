# kheck

kheck is the logging library of Davils: typed records, routing through a hierarchy of loggers, masking of secrets and
personal data, deterministic sampling, deduplication and rate limits, a plain layout with ANSI themes, JSON layouts
for the Elastic Common Schema, Logstash and OpenTelemetry, bounded queues with overflow policies, resilient sinks with
retries, circuit breakers, time limiters and fallbacks, tamper-evident integrity chains, statistics, meters, health and
events, and bridges for SLF4J 2 and `java.util.logging`, for Kotlin on the JVM, on WebAssembly (`wasmJs`) and on
Kotlin/Native (`linuxX64`, `macosArm64`, `mingwX64`). It implements `kore-kheck`, the logging API of
[Kore](https://github.com/davils-com/kore), and is built on Kore and the Davils libraries
[kontinuity](https://github.com/davils-com/kontinuity), [krypt](https://github.com/davils-com/krypt),
[knot](https://github.com/davils-com/knot), [konfetti](https://github.com/davils-com/konfetti),
[kollect](https://github.com/davils-com/kollect), [katalog](https://github.com/davils-com/katalog) and
[konfig](https://github.com/davils-com/konfig), and published under the [Apache License 2.0](LICENSE). The engine
writes no file and opens no connection: `kheck-katalog` writes logs only through a file system of katalog the
application hands over, `kheck-konfig` reads the logging from a configuration file of konfig, and every other
destination is a sink of the application.

| Module | Artifact | What it holds |
|---|---|---|
| `kheck-core` | `com.davils:kheck-core` | The engine behind the `Logger` of `kore-kheck`: configuration, routing, filters, enrichment, masking, sampling, the plain and JSON layouts, the console and custom sinks, resilience and integrity chains of sinks, statistics, meters, health and events, the closing of the logging in a [knot](https://github.com/davils-com/knot) shutdown and the unexpected failures of knot written as records |
| `kheck-katalog` | `com.davils:kheck-katalog` | The file sink on the file system of [katalog](https://github.com/davils-com/katalog): rotation by size and time, dated archives, retention, gzip, an exclusive lock, crash recovery and integrity chains across files with their verification |
| `kheck-konfig` | `com.davils:kheck-konfig` | The whole logging with its sinks from a configuration file of [konfig](https://github.com/davils-com/konfig): validated, overridable by the environment, with secrets by reference, and followed when the file changes |
| `kheck-slf4j` | `com.davils:kheck-slf4j` | The SLF4J 2 provider: loggers, MDC, markers and key value pairs routed into kheck; JVM only |
| `kheck-jul` | `com.davils:kheck-jul` | The bridge of `java.util.logging` with the levels of kheck mirrored into JUL; JVM only |
| `kheck-testing` | `com.davils:kheck-testing` | Test support: recording loggers, capturing sinks, a fake terminal, record builders, recorded diagnostics and the contract of a sink |
| `kheck-bom` | `com.davils:kheck-bom` | One version for every module |

kheck requires Kotlin 2.5 or newer and, on the JVM, JDK 25. On Wasm it is tested under Node.js. `kheck-slf4j` and
`kheck-jul` are for the JVM only. On Kotlin/Native the hash mask and the integrity chains run on `libcrypto` of
OpenSSL 3 through krypt, linked dynamically: the system's on Linux, that of Homebrew (`openssl@3`) on macOS and that of
MSYS2 (`mingw-w64-x86_64-openssl`) on Windows.

## Installation

kheck is published to the Davils repository, not to Maven Central:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://repo.davils.com/releases") }
            filter { includeGroupAndSubgroups("com.davils") }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
dependencies {
    implementation(platform("com.davils:kheck-bom:3.0.1"))
    implementation("com.davils:kheck-core")
    runtimeOnly("com.davils:kheck-slf4j")
    testImplementation("com.davils:kheck-testing")
}
```

The BOM pins every module to one version. A Maven build imports it, which manages the JVM artifact of every module:

```xml
<!-- pom.xml -->
<repositories>
    <repository>
        <id>davils</id>
        <url>https://repo.davils.com/releases</url>
    </repository>
</repositories>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.davils</groupId>
            <artifactId>kheck-bom</artifactId>
            <version>3.0.1</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>com.davils</groupId>
        <artifactId>kheck-core-jvm</artifactId>
    </dependency>
</dependencies>
```

`kheck-slf4j` and `kheck-jul` exist for the JVM alone and keep their name without `-jvm`.

A library that only logs depends on `com.davils:kore-kheck` of Kore alone and takes a `Logger` from its caller; the
`Logger` of `kheck-core` implements it.

## A short tour

```kotlin
val logging = logging(applicationScope, Dispatchers.Default) {
    level = LogLevel.Info
    console { format = plain { theme = PlainTheme.Default } }
    console("json") {
        target = ConsoleTarget.StandardError
        format = json { layout = JsonLayout.Ecs }
        markers = setOf(LogMarker.AUDIT)
        isExclusive = true
    }
    logger("com.example.audit") { sinks("json") }
    logger("com.example.db") { level = LogLevel.Warn }
    mask { rules(MaskingRules.PERSONAL_DATA) }
    sample {
        dedupe(window = 10.seconds)
        limit(records = 100, per = 1.seconds, key = RateLimitKey.PerLogger)
    }
    enrich {
        field(name = "service", value = "billing")
        hostname()
    }
}

val logger = logging.logger<InvoiceService>()

logger.info {
    field(name = "invoice", value = invoice.id)
    duration("took", elapsed)
    "Invoice sent"
}

withLogContext({ field(name = "tenant", value = tenant) }) {
    logger.warn {
        cause(failure)
        marker(LogMarker.AUDIT)
        "Payment refused"
    }
}

logging.levels.set("com.example.db", LogLevel.Debug)
logging.statistics()
logging.health()
logging.close(5.seconds)
```

A call of a logger returns at once: the record goes into a bounded intake, and the coroutine of the logging filters,
samples, enriches and masks it before each sink writes it on a coroutine of its own. The block of a disabled level is
never run.

## Resilience, integrity and operations

```kotlin
val environment = environment { timeSource = TimeSource.Monotonic }
val breaker = circuitBreaker("audit.breaker", environment) { waitInOpenState = fixed(30.seconds) }
val limiter = timeLimiter("audit.limiter", environment) { timeout = 2.seconds }

val logging = logging(applicationScope, Dispatchers.Default) {
    sink("audit", collector) {
        stages(breaker, limiter)
        integrity {
            key = auditKey
            anchor { store.lastSeal() }
        }
        fallback = "console"
    }
    console()
    events(bus)
}
val meters = logging.bindTo(registry, labels = mapOf("service" to "billing"))
val health = logging.healthIndicator()
```

- **Resilience** comes from [kontinuity](https://github.com/davils-com/kontinuity): every stage a sink is given, such
  as a retry, a circuit breaker, a time limiter or a whole `resilience { }` policy, wraps every write. A refusal, such
  as an open breaker, sends the batch straight to the fallback and counts it as rejected.
- **Integrity chains** seal every line of a sink with an HMAC over the previous seal and the line. The sink receives
  the seal in `LogLine.seal` and stores it with the line, inline or as the lines of `ChainLines` next to its log;
  `IntegrityChain.verify` proves the log intact or names the first line that was changed, removed, added or moved. The
  chain shows tampering; it prevents neither tampering nor loss.
- **Cryptography** comes from [krypt](https://github.com/davils-com/krypt) under the policy of `crypto`; a hash mask or
  a chain whose algorithm the policy refuses is refused with the configuration.
- **Events** go to the listeners of `onEvent { }` and, with `events(bus)`, to the topic `kheck.logging` of a
  [konfetti](https://github.com/davils-com/konfetti) bus. **Meters** and the **health indicator** are those of
  [kollect](https://github.com/davils-com/kollect).
- **Shutdown and failures**: `close(timeout)` gives up on sinks that hang and counts what was lost. `logging(...)` of
  `com.davils.kheck.core.lifecycle` closes the logging as the last task of a knot shutdown, after every other task has
  logged, and `logging.failureSink()` writes every unexpected failure that knot catches as an error record. kheck
  installs no hook of its own; the application installs the shutdown and the handler of uncaught failures:

  ```kotlin
  val shutdown = shutdown(applicationScope) {
      logging(logging, timeout = 5.seconds)
      release { task("slf4j-detach") { action { Slf4jBridge.detach() } } }
  }
  val failures = failures(applicationScope) { sinks { sink("log", logging.failureSink()) } }
  ```

- **Own sinks** implement `LogSink` and can check themselves with `LogSinkContract.verify { MySink() }` of
  kheck-testing; `LoggingBuilder.register` gives them a typed DSL of their own.

## Logs in files

`kheck-katalog` writes a log through a file system of [katalog](https://github.com/davils-com/katalog): the local disk
on the JVM, the origin private file system in a browser, or any provider the application mounts.

```kotlin
val files = fileSystem(applicationScope) { storage(directories { application = "inventory" }) { context = Dispatchers.IO } }

val logging = logging(applicationScope, Dispatchers.Default) {
    file(files, Path.parse("logs://inventory.log")) {
        format = json { layout = JsonLayout.Ecs }
        rotation { maxSize = 64.mebibytes; interval = RotationInterval.Daily; zone = TimeZone.UTC }
        retention { maxFiles = 90; maxAge = 90.days; maxTotalSize = 4.gibibytes }
        integrity { key = auditKey }
        fallback = "console"
    }
    console { level = LogLevel.Warn; isExclusive = true }
}

shutdown(applicationScope) { fileLogging(logging, files) }
```

- **Durability**: by default every batch is made durable before the next one, the log before its chain; on the local
  disk that is `fsync`. `Durability.Interval` and `Durability.OnClose` trade safety for throughput.
- **Rotation and retention**: the log rotates before a line that would make it too large and at the start of every
  hour or day, into `inventory.2026-12-02.1.log.gz`; archives beyond the count, the age or the total size are deleted,
  together with their chains. Only the names the sink gives are ever deleted.
- **One writer**: `LockMode.Exclusive` locks `<file>.lock`, so a second process cannot write the same log; its records
  go to its fallback.
- **Crash safety**: an archive a crash left uncompressed is compressed again; a log that ends in a cut line or whose
  chain does not match it is set aside into an archive, and the diagnostics name why. Archives and chains stay
  verifiable with `files.verifyLog(path, crypto, key)`, which reads at most 256 MiB, also after inflating.
- **Failures**: a write the disk refuses, such as when it is full, goes through the stages and to the fallback of the
  sink and is counted; the sink recovers with the next batch.
- **Shutdown**: `fileLogging(logging, files)` closes the logging and then the file system, both in the last phase of the
  shutdown. Closing the file system of the logs with `fileSystem(...)` of katalog would close it before the logging.

## Configuration from a file

`kheck-konfig` reads the logging from the configuration `logging` of a [konfig](https://github.com/davils-com/konfig)
store, such as `logging.yaml` in the configuration directory, and follows it when it changes:

```yaml
level: info
loggers:
  com.example.inventory:
    level: debug
masking:
  rules: [secrets, personal-data]
  mask: hash
  hashKey: ${env:LOG_HASH_KEY}
sampling:
  deduplication: { window: 30s }
  limit: { records: 1000, per: 1s, key: logger }
sinks:
  console:
    type: console
    target: stderr
    level: warn
  audit:
    type: file
    path: logs://audit.log
    markers: [AUDIT]
    exclusive: true
    format: { type: json, layout: ecs }
    rotation: { maxSize: 64 MiB, interval: hourly, zone: UTC }
    retention: { maxFiles: 90, maxAge: 90d }
    compression: gzip:9
    integrity: { key: "${file:/run/secrets/log-chain-key}" }
    fallback: console
```

```kotlin
val store = configStore(applicationScope) {
    inFiles(files)
    secrets { resolver(environmentSecrets()) }
}
val followed = store.logging(applicationScope, Dispatchers.Default, files) { sink("collector", collector) }
val logger = followed.logging.logger("com.example.inventory")
```

- **Strict start**: a file that cannot be read or settings the logging refuses throw before the application runs; a
  missing file means the defaults. Keys the file does not know and secrets written as plain text are refused.
- **Changes** are applied as a whole and atomically; a change the logging refuses keeps the running logging, and the
  diagnostics and the event `ConfigurationRejected` name why. The intake changes only with a restart.
- **The environment** overrides the file, such as `LOGGING_LEVEL=debug`; keys of masking and of integrity chains are
  references such as `${env:…}` or `${file:…}` and never appear in a text or an event.
- **The code** adds what the file leaves out, such as custom sinks; a section, sink or logger declared in both is
  reported as a duplicate.

## What kheck leaves out

| Left out | Why |
|---|---|
| Network sinks of its own | A sink of the application sends records, with the resilience and integrity of every sink |
| Secrets with a value in a record | `secret(name)` holds no value, so no sink can leak it |
| Random sampling | Sampling is deterministic, and kheck never jitters a backoff |

## Design

- **Nothing of a record can fail the caller.** Fields, markers and nested values beyond the limits of
  `com.davils.kore.kheck.Limits` are left out and counted in `omitted`, which every layout writes. Filters, masking,
  listeners, health rules and sinks run isolated; their failures are counted and reported to the diagnostics.
- **Every foreign text is escaped where it is written.** The plain layout escapes control, format and bidirectional
  characters as `\n` or `\u{…}`; the JSON layouts escape them as JSON `\u` escapes, so the text stays exact. Long texts
  are shortened and marked.
- **Secrets never reach a sink.** `secret("token")` stores no value at all; the masking replaces sensitive names,
  JWTs, bearer and basic credentials, private keys, cloud and Git tokens, assignments of passwords, and, when enabled,
  card numbers, IBANs and email addresses. A masking key for hashed values is copied and never shown.
- **No thread of its own.** The application hands kheck the scope and the dispatcher; on the JVM the bridges of SLF4J
  and JUL are the only process-wide state, because those frameworks are process-wide.
- **Deterministic sampling.** A rate of 0.25 writes exactly every fourth record; no randomness is involved.

## Platforms

| Feature | JVM | WebAssembly | Kotlin/Native |
|---|---|---|---|
| Console | `System.out` and `System.err`, colors detected from the terminal and the environment | `console.log` and `console.error`, no colors by default | `stdout` and `stderr` of the C library, colors detected from the terminal and the environment |
| Context of coroutines (`withLogContext`, MDC) | follows the coroutine across threads | not visible to a call of a logger; pass fields instead | not visible to a call of a logger; pass fields instead |
| Callers and stack frames | located with `StackWalker` | not available | read from the stack trace of Kotlin/Native; files and lines only in a binary with debug information |
| `LogOverflow.Block` on the intake | blocks the caller up to the wait | drops the record, a single thread cannot wait | blocks the caller up to the wait |
| Named time zones of the plain layout | from the JDK | need the time zone database of `kotlinx-datetime` | from the time zone database of the operating system |
| Guard against a sink that logs while it writes | thread-local | none | none |
| Names of anonymous and local classes (`LoggerName.of`) | the binary name, such as `Service$1` | the simple name or the root | the simple name or the root |
| Hash mask and integrity chains | JCA through krypt | WebCrypto through krypt, which a browser offers only in a secure context | OpenSSL 3 through krypt |
| Windows hosts for the colors of the console | detected by knot | detected by knot, also under Node.js | detected by knot |
| Files of `kheck-katalog` | the local disk of katalog, appended with `O_APPEND` and made durable with `fsync` | the origin private file system of a browser, committed on every flush; under Node.js not available, so records go to the fallback | the local disk of katalog, as on the JVM |
| gzip of archives | deflated as they are read, at the configured level | `CompressionStream` of the runtime, in memory and without a level; without it, archives stay uncompressed and the diagnostics say so | deflated with zlib of the platform as they are read, at the configured level |

## Building

```bash
./gradlew check
```

See [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md) for the rules of the code base and
[SECURITY.md](SECURITY.md) for reporting a vulnerability.
