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

package com.davils.kheck.konfig.internal

import com.davils.katalog.core.FileSystem
import com.davils.katalog.core.path.Path
import com.davils.kheck.core.EnrichmentBuilder
import com.davils.kheck.core.LoggingBuilder
import com.davils.kheck.core.format.LogFormat
import com.davils.kheck.core.format.json.json
import com.davils.kheck.core.format.plain.plain
import com.davils.kheck.core.intake.IntakeBuilder
import com.davils.kheck.core.mask.MaskingBuilder
import com.davils.kheck.core.route.LoggerBuilder
import com.davils.kheck.core.sample.SamplingBuilder
import com.davils.kheck.core.sink.LogSinkBuilder
import com.davils.kheck.core.sink.console.console
import com.davils.kheck.katalog.FileSinkBuilder
import com.davils.kheck.katalog.file
import com.davils.kheck.konfig.settings.ConsoleSinkSettings
import com.davils.kheck.konfig.settings.EnrichmentSettings
import com.davils.kheck.konfig.settings.FileSinkSettings
import com.davils.kheck.konfig.settings.FormatSettings
import com.davils.kheck.konfig.settings.FormatType
import com.davils.kheck.konfig.settings.IntakeSettings
import com.davils.kheck.konfig.settings.LoggerSettings
import com.davils.kheck.konfig.settings.LoggingSettings
import com.davils.kheck.konfig.settings.MaskingSettings
import com.davils.kheck.konfig.settings.SamplingSettings
import com.davils.kheck.konfig.settings.SinkSettings
import com.davils.kore.kheck.record.LogMarker

private const val NO_FILE_SYSTEM: String =
    "The logging settings declare a file sink, but no file system of katalog was given"

internal fun LoggingBuilder.applied(settings: LoggingSettings, files: FileSystem?) {
    settings.level?.let { found -> level = found }
    settings.loggers.forEach { (name, logger) -> logger(name) { applied(logger) } }
    settings.masking?.let { masking -> mask { applied(masking) } }
    settings.sampling?.let { sampling -> sample { applied(sampling) } }
    settings.intake?.let { intake -> intake { applied(intake) } }
    settings.enrichment?.let { enrichment -> enrich { applied(enrichment) } }
    settings.sinks.forEach { (name, sink) ->
        declared(
            name = name,
            sink = sink,
        ) { files ?: throw IllegalArgumentException(NO_FILE_SYSTEM) }
    }
}

private fun LoggerBuilder.applied(settings: LoggerSettings) {
    settings.level?.let { found -> level = found }
    settings.isAdditive?.let { found -> isAdditive = found }
    isCallerIncluded = settings.isCallerIncluded
    settings.sinks.forEach { name -> sinks(name) }
}

private fun MaskingBuilder.applied(settings: MaskingSettings) {
    settings.isDefaultsIncluded?.let { found -> isDefaultsIncluded = found }
    settings.mask?.let { found -> default = found }
    settings.hashKey?.let { secret -> hashKey = KeyMaterial.keyOf(secret) }
    keys(settings.keys)
    rules(MaskingRuleNames.rulesOf(settings.rules))
}

private fun SamplingBuilder.applied(settings: SamplingSettings) {
    settings.rate?.let { found -> rate = found }
    settings.alwaysFrom?.let { found -> alwaysFrom = found }
    settings.deduplication?.let { dedupe -> dedupe(window = dedupe.window, maxEntries = dedupe.maxEntries) }
    settings.limit?.let { found -> limit(records = found.records, per = found.per, key = found.key) }
}

private fun IntakeBuilder.applied(settings: IntakeSettings) {
    settings.capacity?.let { found -> capacity = found }
    settings.overflow?.let { found -> overflow = found }
}

private fun EnrichmentBuilder.applied(settings: EnrichmentSettings) {
    settings.fields.forEach { (name, value) -> field(name = name, value = value) }
    if (settings.isHostnameIncluded) hostname()
    if (settings.isProcessIdIncluded) processId()
    if (settings.isUserIncluded) user()
}

private fun LoggingBuilder.declared(name: String, sink: SinkSettings, files: () -> FileSystem) {
    when (sink) {
        is ConsoleSinkSettings -> {
            console(name) {
                target = sink.target
                shared(sink)
            }
        }

        is FileSinkSettings -> {
            file(fileSystem = files(), path = Path.parse(sink.path), name = name) { applied(sink) }
        }
    }
}

private fun FileSinkBuilder.applied(settings: FileSinkSettings) {
    shared(settings)
    rotation {
        maxSize = settings.rotation.maxSize
        interval = settings.rotation.interval
        zone = Zones.of(settings.rotation.zone)
        isRotatedOnStart = settings.rotation.isRotatedOnStart
    }
    retention {
        maxFiles = settings.retention.maxFiles
        maxAge = settings.retention.maxAge
        maxTotalSize = settings.retention.maxTotalSize
    }
    settings.compression?.let { found -> compression = found }
    settings.durability?.let { found -> durability = found }
    settings.lock?.let { found -> lock = found }
    settings.lockTimeout?.let { found -> lockTimeout = found }
    settings.maxWrite?.let { found -> maxWrite = found }
}

private fun LogSinkBuilder<*>.shared(settings: SinkSettings) {
    settings.level?.let { found -> level = found }
    settings.format?.let { found -> format = formatOf(found) }
    settings.overflow?.let { found -> overflow = found }
    settings.capacity?.let { found -> capacity = found }
    settings.maxBatch?.let { found -> maxBatch = found }
    markers = settings.markers.map(::LogMarker).toSet()
    isExclusive = settings.isExclusive
    fallback = settings.fallback
    settings.integrity?.let { chain ->
        integrity {
            key = KeyMaterial.keyOf(chain.key)
            algorithm = chain.algorithm
        }
    }
}

private fun formatOf(settings: FormatSettings): LogFormat = when (settings.type) {
    FormatType.Plain -> {
        plain {
            settings.colors?.let { found -> colorMode = found }
            zone = Zones.of(settings.zone)
        }
    }

    FormatType.Json -> {
        json { settings.layout?.let { found -> layout = found } }
    }
}
