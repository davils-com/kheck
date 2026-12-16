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

plugins {
    id("kheck.serialization-library")
}

kreate {
    project {
        description = "The configuration of kheck from a file through konfig: the whole logging with its loggers, " +
            "masking, sampling, intake, enrichment and console and file sinks as YAML, validated, migrated and " +
            "followed when it changes, for the JVM and WebAssembly."
    }
}

dependencies {
    commonMainApi(project(":kheck-core"))
    commonMainApi(project(":kheck-katalog"))
    commonMainApi(libs.konfig.core)
    commonMainApi(libs.konfig.store)
    commonMainApi(libs.kotlinx.serialization.core)
}

val testConfigurations: Set<String> = setOf(
    "commonUnitTestImplementation",
    "wasmJsTestImplementation",
    "nativeTestImplementation",
)

configurations.matching { configuration -> configuration.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.create(project(":kheck-testing")))
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
    dependencies.add(project.dependencies.create(libs.konfig.testing.get()))
    dependencies.add(project.dependencies.create(libs.knot.testing.get()))
    dependencies.add(project.dependencies.create(libs.kotlinx.serialization.json.get()))
}
