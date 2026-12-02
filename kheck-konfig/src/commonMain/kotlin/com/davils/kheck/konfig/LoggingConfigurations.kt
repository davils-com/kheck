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

package com.davils.kheck.konfig

import com.davils.katalog.core.FileSystem
import com.davils.kheck.core.Logging
import com.davils.kheck.core.LoggingBuilder
import com.davils.kheck.core.Reconfiguration
import com.davils.kheck.konfig.internal.applied
import com.davils.kheck.konfig.settings.LoggingSettings
import com.davils.konfig.core.ConfigDefinition
import com.davils.konfig.core.configuration
import com.davils.konfig.core.policy.OnPlaintextSecret
import com.davils.konfig.core.policy.OnUnknown
import com.davils.konfig.core.validated
import com.davils.konfig.store.Config
import com.davils.konfig.store.ConfigStore
import com.davils.kore.core.failure.attempted
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import com.davils.kheck.core.logging as started

/**
 * The default prefix of the environment variables that override the logging settings, such as `LOGGING_LEVEL=debug`
 * or `LOGGING_SINKS__FILE__LEVEL=warn`.
 *
 * @since 2.0.0
 */
public const val DEFAULT_ENVIRONMENT_PREFIX: String = "LOGGING"

private const val UNNAMED: String = "Throwable"

/**
 * The configuration `logging` of konfig, version 1: the [LoggingSettings] in `logging.yaml` of the store.
 *
 * It refuses keys it does not know and secrets written as plain text, so a typing error or a key in the file is an
 * error and not silently ignored, and it checks every section with [LoggingSettings.validate] before a value is
 * handed out. Keys are written in YAML as they are named here, such as `maxSize` or `lockTimeout`; a sink is named
 * by its `type`, `console` or `file`.
 *
 * @since 2.0.0
 */
public val loggingConfiguration: ConfigDefinition<LoggingSettings> = configuration("logging") {
    policies {
        onUnknown = OnUnknown.Fail
        onPlaintextSecret = OnPlaintextSecret.Refuse
    }
    validated()
}

/**
 * Lays [settings] over what this block declared so far: every section of the file replaces that section, and every
 * sink and logger of the file is added under its name.
 *
 * A section, sink or logger the code declares as well is reported as a duplicate when the logging is built, so the
 * code declares only what the file leaves out, such as custom sinks. Keys of masking and of integrity chains become
 * keys of krypt; the bytes of their text are wiped after the key is made, while the text itself stays a string of
 * konfig.
 *
 * @receiver the logging being configured.
 * @param settings the settings of the file.
 * @param files the file system of katalog the file sinks write to; required when the settings declare one.
 * @throws IllegalArgumentException if the settings declare a file sink and [files] is `null`.
 * @since 2.0.0
 */
public fun LoggingBuilder.settings(settings: LoggingSettings, files: FileSystem? = null) {
    applied(settings = settings, files = files)
}

/**
 * Applies every change of [config] to this logging, on [scope], until the logging or the scope closes.
 *
 * Each change builds the whole configuration again, [base] first and then the settings, and applies it with
 * [Logging.reconfigure]; values equal to [applied], the settings the logging was built from, are skipped. A change
 * the logging refuses, such as an invalid size, keeps the running configuration: the diagnostics name the codes of
 * the refusal and the logging publishes its `ConfigurationRejected` event. A change of the intake waits for a restart,
 * as konfig holds it back.
 *
 * @receiver the logging to reconfigure.
 * @param config the open configuration of konfig.
 * @param scope where the changes are collected, the scope of the application.
 * @param files the file system of katalog the file sinks write to.
 * @param applied the settings the logging was built from, which are not applied again; `null` to apply the first.
 * @param base declares what the code adds to the file, such as custom sinks.
 * @return the job that follows the configuration; cancel it to stop.
 * @since 2.0.0
 */
public fun Logging.follow(
    config: Config<LoggingSettings>,
    scope: CoroutineScope,
    files: FileSystem? = null,
    applied: LoggingSettings? = null,
    base: LoggingBuilder.() -> Unit = {},
): Job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
    var current = applied
    config.value.takeWhile { !isClosed }.collect { settings ->
        if (settings != current) {
            current = settings
            reconfigured(settings = settings, files = files, base = base)
        }
    }
}

/**
 * Opens the configuration `logging` of this store, builds the logging from it and follows it, in one call.
 *
 * Starting is strict: a file that cannot be opened or read throws a [com.davils.konfig.store.ConfigOpenException],
 * and settings the logging refuses throw a [com.davils.kore.core.validation.report.ValidationException]; a missing
 * file means the defaults, which add nothing to [base]. After the start, every change is applied as [follow]
 * describes and a refused change keeps the running logging.
 *
 * @receiver the store of konfig, such as `configStore(scope) { inFiles(fileSystem) }`.
 * @param scope the scope of the logging and of following its configuration.
 * @param dispatcher the dispatcher of the logging.
 * @param files the file system of katalog the file sinks write to.
 * @param environmentPrefix the prefix of the environment variables that override the file, or `null` for none;
 *   [DEFAULT_ENVIRONMENT_PREFIX] by default.
 * @param base declares what the code adds to the file, such as custom sinks or a fallback sink.
 * @return the logging, its configuration and the job that follows it; close it at the end of the application.
 * @throws com.davils.konfig.store.ConfigOpenException if the configuration cannot be opened.
 * @throws com.davils.kore.core.validation.report.ValidationException if the logging refuses the settings.
 * @throws IllegalArgumentException if the settings declare a file sink and [files] is `null`.
 * @since 2.0.0
 */
public suspend fun ConfigStore.logging(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
    files: FileSystem? = null,
    environmentPrefix: String? = DEFAULT_ENVIRONMENT_PREFIX,
    base: LoggingBuilder.() -> Unit = {},
): FollowedLogging {
    val config = openOrThrow(loggingConfiguration) { this.environmentPrefix = environmentPrefix }
    val initial = config.value.value
    val created = runCatching {
        started(scope, dispatcher) {
            base()
            settings(settings = initial, files = files)
        }
    }
    if (created.isFailure) config.close()
    val logging = created.getOrThrow()
    val job = logging.follow(config = config, scope = scope, files = files, applied = initial, base = base)
    return FollowedLogging(logging = logging, config = config, job = job)
}

private suspend fun Logging.reconfigured(
    settings: LoggingSettings,
    files: FileSystem?,
    base: LoggingBuilder.() -> Unit,
) {
    val result = attempted {
        reconfigure {
            base()
            settings(settings = settings, files = files)
        }
    }
    result.exceptionOrNull()?.let { failure ->
        val type = failure::class.simpleName ?: UNNAMED
        configuration.diagnostics.report("could not apply the logging settings: $type")
    }
    val refusal = result.getOrNull() as? Reconfiguration.Rejected ?: return
    val codes = refusal.report.errors.joinToString { violation -> violation.code.value }
    configuration.diagnostics.report("rejected the logging settings: $codes")
}
