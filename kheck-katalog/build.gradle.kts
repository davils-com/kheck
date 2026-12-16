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
    id("kheck.kotlin-library")
}

kreate {
    project {
        description = "The file sink of kheck on the file system of katalog: size and time rotation, dated archives, " +
            "retention by count, age and total size, gzip, an exclusive lock, crash recovery and integrity chains " +
            "across files, for the JVM and WebAssembly."
    }
}

dependencies {
    commonMainApi(project(":kheck-core"))
    commonMainApi(libs.katalog.core)
}

val testConfigurations: Set<String> = setOf(
    "commonUnitTestImplementation",
    "wasmJsTestImplementation",
    "nativeTestImplementation",
)

configurations.matching { configuration -> configuration.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.create(project(":kheck-testing")))
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
}

configurations.matching { configuration -> configuration.name == "jvmUnitTestImplementation" }.configureEach {
    dependencies.add(project.dependencies.create(libs.katalog.local.get()))
}
