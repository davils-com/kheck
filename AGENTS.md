# AGENTS.md

Binding rules for every agent and every person working in this repository. kheck is the logging library of Davils:
typed records, routing, masking, sampling, plain and JSON layouts, sinks with bounded queues, statistics, health and
events, and bridges for SLF4J 2 and `java.util.logging`, for Kotlin on the JVM, on WebAssembly (`wasmJs`) and on
Kotlin/Native (`linuxX64`, `macosArm64`, `mingwX64`). It implements `kore-kheck`, the logging API of
[Kore](https://github.com/davils-com/kore), and is built on Kore. It is published under the Apache License 2.0 and is
built to the standard it is used for, with security first.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `kheck-core` | `com.davils:kheck-core` | The engine behind the `Logger` of `kore-kheck`: configuration, routing, filters, enrichment, masking, sampling, layouts, console and custom sinks, statistics, health, events, and in `lifecycle` the closing in a knot shutdown and the failures of knot as records |
| `kheck-slf4j` | `com.davils:kheck-slf4j` | The SLF4J 2 provider; JVM only |
| `kheck-jul` | `com.davils:kheck-jul` | The bridge of `java.util.logging`; JVM only |
| `kheck-katalog` | `com.davils:kheck-katalog` | The file sink on a file system of katalog: rotation, retention, gzip, the lock, crash recovery and integrity chains across files |
| `kheck-konfig` | `com.davils:kheck-konfig` | The logging with its sinks from the configuration `logging` of konfig, followed when it changes |
| `kheck-testing` | `com.davils:kheck-testing` | Test support; never on a production class path |
| `kheck-bom` | `com.davils:kheck-bom` | The bill of materials of every published module and of the `-jvm` artifact of the multiplatform ones for Maven; `kheckBomCheck` compares the POM with the modules |
| `kheck-benchmark` | - | JMH benchmarks of the hot paths; never published |
| `build-logic` | - | One convention plugin per Kreate concern; they hold nothing but `plugins { }` and `kreate { }`, except `kheck.bom` with the task `BomCheck` |

The root package of a module is `com.davils.kheck.<module without kheck- and without hyphens>`, such as
`com.davils.kheck.core`, and its Java module, named as `Automatic-Module-Name`, has the same name. The code is ported
from the logging of an internal Davils project, its file sink and its configuration binding included. Only
`kheck-katalog` touches storage, and only through a `FileSystem` of katalog the application hands over; `kheck-konfig`
reads only through a `ConfigStore` of konfig; every other module touches no file and opens no connection. It builds
on the Davils libraries that replace the common modules of that project: kontinuity for the resilience of sinks,
krypt for keys and MACs, knot for the environment, the platform, the shutdown and the failures, konfetti for events,
kollect for meters and health, katalog for files and konfig for the configuration.

## Targets

`kheck-core`, `kheck-katalog`, `kheck-konfig` and `kheck-testing` are Kotlin Multiplatform libraries for `jvm`,
`wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`; the Wasm tests run under Node.js. `kheck-slf4j` and `kheck-jul`
have the `jvm` target alone. The logger, its levels, names and records are `kore-kheck` of Kore, which `kheck-core`
exposes as an API dependency; kheck never declares a logging API of its own.

- Code lives in `src/commonMain/kotlin`. What a platform offers differently, such as thread-locals, stack frames, the
  standard streams and blocking, hides behind an `internal expect fun` in `com.davils.kheck.core.internal.platform`
  (`com.davils.kheck.katalog.internal.platform` for the compression of `kheck-katalog`), in `<Role>.kt` with its
  `actual` in `<Role>.jvm.kt`, `<Role>.wasmJs.kt` and `<Role>.native.kt`. kheck declares no `expect` or `actual`
  class.
- Kotlin/Native reaches the operating system only through the platform libraries (`platform.posix`), never through a
  `cinterop` of its own, and every use of foreign memory sits behind a file-level `@file:OptIn`. The native tests link
  `libcrypto` of OpenSSL 3 through krypt, so a machine that runs them has it installed. What knot already detects,
  such as the host system, is read from knot and not detected again.
- JavaScript interop is written with `@JsFun` externals in `src/wasmJsMain/kotlin` only.
- The README lists what differs between the targets; a new difference is added there.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green: compilation with warnings as errors, Detekt with the Kreate rule set and
`allRules` over main and test sources, the tests on the JVM and on Wasm, Kover at 97 % of lines, branches and
instructions, the API and semver check, the license header and changelog checks, every Trivy scan, the standards
audit and the assurance gate. `check` needs the network. The build runs on JDK 25.

## Code rules

The rules of Kore apply unchanged; the most important ones:

- **License header first**, byte for byte as in the existing files.
- **No comments.** Names, types and tests carry the intent.
- **KDoc on public API only**, with `@param`, `@return`, `@throws` and `@since`, stating behaviour on invalid input,
  limits, thread safety and security considerations.
- **No `else`**, at most two `return` statements per function, **at most two chained calls**, named arguments for
  calls with more than three arguments or several arguments of one type.
- **One top-level type per file; no package for a single file** except the root package and `internal` packages.
- **No `!!`, no `lateinit`, explicit API, no library prefix** in names, no public `data class`: a public value
  declares its properties in the constructor and writes `equals`, `hashCode` and `toString` by hand; `UseDataClass`
  is off in `detekt.yaml` for that reason.
- **Ordered, read-only collections.** Public maps and sets of kheck keep the order of insertion through
  `orderedCopy()` of Kore (`com.davils.kore.core.collection`); lists use `immutableList()` of Kore. `immutableMap()`
  and `immutableSet()` of Kore lose the order and are not used for fields, markers or declarations.
- **Atomics** from `kotlin.concurrent.atomics`; **randomness** is not used at all — sampling is deterministic, and the
  backoffs kheck builds with kontinuity are never jittered.
- **Nothing global.** No mutable singletons and no threads or timers of the library's own; the application hands the
  scope and the dispatcher to `logging`. The only process-wide state is `Slf4jBridge` and the thread-locals of the log
  context on the JVM and Kotlin/Native, because SLF4J and thread-bound context are process-wide by nature. kheck never
  registers a shutdown hook; the application closes its logging, directly or through `lifecycle` of `kheck-core`, and
  closes the file system of `kheck-katalog` after it, such as with `fileLogging`. Resilience instances, buses,
  registries and cryptography come from the application, built on its own scope, time source and policy.

## Logging rules

- **A call of a logger never fails and never blocks for long.** What exceeds the limits of
  `com.davils.kore.kheck.Limits` is left out and counted in `omitted`, which every layout writes. Only
  `LogOverflow.Block` on the intake may wait, bounded by its `maxWait`.
- **Foreign code is contained.** Filters, validators of masking rules, listeners, health rules, formats and sinks run
  inside `isolated` or `attempted` of Kore. A failing filter accepts, a failing masking drops the record, a failing
  sink is retried as configured and then handed to its fallback; every failure is counted and reported to the
  diagnostics. Failures of the platform pass through, and so does the cancellation of the logging itself; a
  cancellation that foreign code throws counts as its failure.
- **Every loss is counted.** Dropped records of the intake and of every sink, suppressed records per reason, records
  after close, reentrant records and failed listeners appear in `LoggingStatistics`.

## Security rules

- **Escape untrusted text exactly once, at the sink.** The plain layout writes every message, field, name, thread and
  stack trace through the sanitizer of `format/text`; the JSON layouts escape through `JsonWriter`. Both use
  `SafeText.isSafe` of Kore for the classification of code points and shorten text above `Limits.MAX_TEXT_LENGTH`.
  Every `toString` that shows foreign text goes through `SafeText`.
- **Secrets never leak.** `LogValue.Secret` holds no value. Keys are `SecretKey`s of krypt, never shown, wiped on
  `destroy()`. No hand-written cryptography: MACs and digests come from krypt under the policy of the logging.
  A `toString` never shows a field value, the message of a cause or a key.
- **Masking fails closed.** A validator that throws drops the record.
- **Every sink has an injection test** with the hostile fragments of `kore-testing`.
- **Files are trusted only as far as they prove themselves.** The file sink appends only its own lines, deletes only
  the names it gives, and sets a log aside into an archive instead of appending to one that ends in a cut line or
  whose chain does not match it. A verification reads at most its limit, also after inflating an archive.
- **Configuration files fail closed.** `kheck-konfig` refuses unknown keys and secrets written as plain text, checks
  every section before it is applied, and keeps the running logging when a change is refused.

## Tests

- Kotest `FunSpec` only, Kotest assertions only, no mocking library; fakes come from `kheck-testing` or a `fixture`.
- Tests live in `src/commonUnitTest/kotlin` in the package of the code they test; tests that need the JVM, such as
  crashes with a `VirtualMachineError`, threads, `StackWalker` or thread-bound context, live in
  `src/jvmUnitTest/kotlin`, and in `src/unitTest/kotlin` of the JVM-only modules. Logic that a platform seam only
  calls, such as the parsing of a native stack trace, lives in `commonMain` so its tests run on every target. A
  `fixture` folder holds at least two files.
- The native tests run on a host of their operating system only; the build compiles the tests of the other native
  targets, so they fail to compile on every machine.
- Virtual time through the test scope of Kotest (`coroutineTestScope = true`), its `testScheduler` and
  `backgroundScope`, and the `TestClock` of `kore-testing`. `runTest` never stands in a test: on WebAssembly it returns
  a promise that Kotest does not wait for, so the test counts as passed whatever it asserts. Tests of the real disk run
  in real time in `src/jvmUnitTest/kotlin`, because katalog bounds every operation with a timeout that virtual time
  would trip; on Wasm, work the runtime does asynchronously, such as `CompressionStream`, runs outside every operation
  of katalog.

## Build

- Every module applies exactly one plugin, `kheck.kotlin-library`, `kheck.serialization-library` for a module with
  `@Serializable` types, `kheck.jvm-library`, `kheck.bom` or `kheck.benchmark`, and declares nothing but its
  description and its dependencies.
- Dependencies are declared in `gradle/libs.versions.toml`. JetBrains libraries and the Davils libraries Kore,
  kollect, konfetti, kontinuity, krypt, knot, katalog, konfig and kaml may be added when needed; every other
  dependency, such as `slf4j-api`, needs the approval of a maintainer. None of them may depend on kheck.
- After a dependency changes, refresh the locks and the verification metadata and review what changed:

  ```bash
  ./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --no-configuration-cache
  ```

  ```bash
  ./gradlew --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache check
  ```

- An `ignore` rule of the assurance gate has a reason, the exact module and an expiry no more than six months ahead.
- A Davils library that is not released yet comes from Kreate's local development: `./gradlew kreateLocalPublish` in
  its repository, an ordinary build here. `kreateSettings.localRepository` in both settings files and the trust rule
  for `-local-SNAPSHOT` builds in `gradle/verification-metadata.xml` admit those builds and nothing else; the pipeline
  removes the rule before every CI build. Local mode refuses `--write-locks` and `--write-verification-metadata`, so
  the lock state of the configurations that resolve a local build is recorded once the library is released.

## Kore internals

kheck opts into these `@DavilsInternal` declarations of Kore: `SafeText.text`, `SafeText.quoted`, `SafeText.isSafe`,
`SafeText.REDACTED`, `immutableList` and `orderedCopy` of `kore-core`, and the constructor of `LogFieldsBuilder` and
`LogFieldsBuilder.collected` of `kore-kheck`. The host system comes from knot, no longer from `HostPlatform` and
`OperatingSystem` of Kore. A new use is added here and to the table of Kore's `AGENTS.md`.

## Public API

The `api/*.api` dumps are the contract. A deliberate change is recorded with `./gradlew kreateApiDump` (and
`updateKotlinAbi` for the multiplatform modules) and gets a `CHANGELOG.md` entry. A breaking change needs a major
version.

## Releases

The version lives in `gradle.properties`. Every build without a release tag is a `-SNAPSHOT`; a release is a tag
without a `v` on a commit of `main`, published to `https://repo.davils.com`, never to Maven Central.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope. Small commits, one
concern each. Commit only when asked. No `Co-Authored-By` trailer and no other attribution to tools or AI assistants.
