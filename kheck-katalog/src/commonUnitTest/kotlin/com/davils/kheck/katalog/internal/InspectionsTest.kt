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

package com.davils.kheck.katalog.internal

import com.davils.katalog.core.append.FlushPolicy
import com.davils.katalog.core.file.FileException
import com.davils.katalog.core.file.FileFailure
import com.davils.katalog.core.file.FileResult
import com.davils.katalog.core.path.Path
import com.davils.kheck.core.integrity.LogSeal
import com.davils.kheck.katalog.Durability
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.fixture.Disk
import com.davils.kheck.katalog.fixture.files
import com.davils.krypt.core.algorithm.MacAlgorithm
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.seconds

private val ORIGIN: LogSeal = LogSeal.origin(MacAlgorithm.HmacSha256)
private val NEXT: LogSeal = LogSeal(sequence = 1L, mac = ORIGIN.mac)
private const val SIZE: Long = 4L

class InspectionsTest : FunSpec({
    context("problems of a log") {
        test("names every way a chain fails its log") {
            problemOf(stored = StoredChain.Missing, size = 0L, expected = null).shouldBeNull()
            problemOf(stored = StoredChain.Missing, size = 0L, expected = ORIGIN).shouldBeNull()
            problemOf(stored = StoredChain.Missing, size = SIZE, expected = null) shouldBe "it has no chain"
            problemOf(stored = StoredChain.Malformed("line 2 is malformed"), size = SIZE, expected = null) shouldBe
                "its chain line 2 is malformed"
            val short = StoredChain.Valid(last = NEXT, loggedBytes = 2L)
            problemOf(stored = short, size = SIZE, expected = null) shouldBe
                "its chain covers 2 of its 4 bytes"
            val whole = StoredChain.Valid(last = NEXT, loggedBytes = SIZE)
            problemOf(stored = whole, size = SIZE, expected = ORIGIN) shouldBe
                "its chain does not end where the logging goes on"
            problemOf(stored = whole, size = SIZE, expected = NEXT).shouldBeNull()
        }

        test("finds a cut line at the end of a log") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                disk.memory.put(path = "app/whole.log", text = "whole\n")
                disk.memory.put(path = "app/cut.log", text = "cu")

                files.cutOf(path = Path.parse("logs://app/whole.log"), size = 6L).shouldBeNull()
                files.cutOf(path = Path.parse("logs://app/cut.log"), size = 2L) shouldBe "it ends in a cut line"
                files.cutOf(path = ACTIVE, size = 0L).shouldBeNull()
            }
        }
    }

    context("results") {
        test("reads attributes, a missing file and a failure") {
            runTest {
                val disk = Disk()
                val files = files(this, disk)
                disk.memory.put(path = "app/app.log", text = "x")

                files.attributesOrNull(ACTIVE).shouldNotBeNull()
                files.attributesOrNull(Path.parse("logs://app/none.log")).shouldBeNull()
                shouldThrow<FileException> { files.attributesOrNull(Path.parse("elsewhere://app.log")) }
            }
        }

        test("accepts what exists already and throws other failures") {
            FileResult.Success(Unit).orExisting()
            FileResult.Failure(ACTIVE, FileFailure.AlreadyExists).orExisting()

            shouldThrow<FileException> { FileResult.Failure(ACTIVE, FileFailure.NotFound).orExisting() }
        }
    }

    context("helpers") {
        test("chooses the flush of katalog for a durability") {
            policyOf(Durability.EachBatch) shouldBe FlushPolicy.OnClose
            policyOf(Durability.OnClose) shouldBe FlushPolicy.OnClose
            policyOf(Durability.Interval(1.seconds)) shouldBe FlushPolicy.Every(1.seconds)
        }

        test("names a failure by its type") {
            typeOf(IllegalStateException("named")) shouldBe "IllegalStateException"
            typeOf(object : RuntimeException("anonymous") {}) shouldBe "Throwable"
        }
    }
})
