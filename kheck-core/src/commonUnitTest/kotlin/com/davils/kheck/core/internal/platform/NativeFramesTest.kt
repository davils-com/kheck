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

package com.davils.kheck.core.internal.platform

import com.davils.kheck.core.record.LogFrame
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

private const val LINE: Int = 42

class NativeFramesTest : FunSpec({
    context("frameOf") {
        test("reads the class, the method, the file and the line of a frame with a location") {
            val line = "at 3   app.kexe   0x0000000100ab12f0 kfun:com.example.Service#handle(kotlin.String){} + 52 " +
                "(/home/build/src/com/example/Service.kt:$LINE:9)"

            val frame = NativeFrames.frameOf(line).shouldNotBeNull()

            frame.className shouldBe "com.example.Service"
            frame.methodName shouldBe "handle"
            frame.fileName shouldBe "Service.kt"
            frame.lineNumber shouldBe LINE
        }

        test("keeps only the name of a file on a Windows path") {
            val line = """at 1   app.exe   0x01 kfun:com.example.Service#run(){} + 8 (C:\work\src\Service.kt:7:1)"""

            NativeFrames.frameOf(line).shouldNotBeNull().fileName shouldBe "Service.kt"
        }

        test("reads a top-level function without a class and a frame without a location") {
            val frame = NativeFrames.frameOf("at 2   app.kexe   0x02 kfun:com.example#main(){} + 16").shouldNotBeNull()

            frame.className shouldBe "com.example"
            frame.methodName shouldBe "main"
            frame.fileName.shouldBeNull()
            frame.lineNumber shouldBe LogFrame.UNKNOWN_LINE
        }

        test("ignores a frame of native code") {
            NativeFrames.frameOf("at 9   libsystem_c.dylib   0x09 start + 4").shouldBeNull()
        }
    }

    context("parsed") {
        test("drops the constructors of the throwable at the top of the trace") {
            val trace = arrayOf(
                "at 0   app.kexe   0x00 kfun:kotlin.Throwable#<init>(kotlin.String?){} + 99",
                "at 1   app.kexe   0x01 kfun:kotlin.Exception#<init>(kotlin.String?){} + 12",
                "at 2   app.kexe   0x02 kfun:com.example.Service#handle(){} + 30",
                "at 3   libsystem_c.dylib   0x03 start + 4",
            )

            val frames = NativeFrames.parsed(trace)

            frames shouldHaveSize 1
            frames.single().methodName shouldBe "handle"
        }

        test("reads nothing from an empty trace") {
            NativeFrames.parsed(emptyArray()).shouldBeEmpty()
        }
    }
})
