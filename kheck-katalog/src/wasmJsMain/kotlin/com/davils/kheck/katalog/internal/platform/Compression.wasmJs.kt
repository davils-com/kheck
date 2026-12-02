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

@file:OptIn(ExperimentalWasmJsInterop::class)

package com.davils.kheck.katalog.internal.platform

import kotlinx.coroutines.await
import kotlin.js.Promise

private const val COMPRESS: Int = 0
private const val DECOMPRESS: Int = 1
private const val BYTE_MASK: Int = 0xff

internal actual fun gzipDeflation(level: Int): Deflation? = BufferedDeflation().takeIf { isCompressionAvailable() }

internal actual suspend fun gunzipped(bytes: ByteArray, maxSize: Long): ByteArray? {
    if (!isCompressionAvailable()) return null
    val outcome = transformed(text = latin1(bytes), mode = DECOMPRESS, maxSize = maxSize.toDouble()).await()
    return bytesOf(settledText(outcome))
}

internal suspend fun compressed(bytes: ByteArray): ByteArray {
    val outcome = transformed(text = latin1(bytes), mode = COMPRESS, maxSize = Double.MAX_VALUE).await()
    return bytesOf(settledText(outcome))
}

private fun settledText(outcome: JsAny): String {
    val failure = failureOf(outcome)
    require(failure == null) { "The runtime could not transform the gzip stream: $failure" }
    return textOf(outcome)
}

private fun latin1(bytes: ByteArray): String =
    CharArray(bytes.size) { index -> (bytes[index].toInt() and BYTE_MASK).toChar() }.concatToString()

private fun bytesOf(text: String): ByteArray = ByteArray(text.length) { index -> text[index].code.toByte() }

@JsFun(
    """() => { try { return typeof CompressionStream === "function" && typeof DecompressionStream === "function" &&
        typeof Blob === "function" && typeof Response === "function"; } catch (e) { return false; } }""",
)
private external fun isCompressionAvailable(): Boolean

@JsFun(
    """(text, mode, maxSize) => { try { const bytes = new Uint8Array(text.length);
        for (let index = 0; index < text.length; index += 1) { bytes[index] = text.charCodeAt(index) & 255; }
        const transform = mode === 0 ? new CompressionStream("gzip") : new DecompressionStream("gzip");
        const reader = new Blob([bytes]).stream().pipeThrough(transform).getReader();
        const parts = []; let total = 0;
        const pump = () => reader.read().then(({ done, value }) => {
            if (done) { return { t: parts.join(""), e: null }; }
            total += value.length;
            if (total > maxSize) { reader.cancel().catch(() => null); return { t: "", e: "TooLarge" }; }
            for (let start = 0; start < value.length; start += 8192) {
                parts.push(String.fromCharCode.apply(null, value.subarray(start, start + 8192))); }
            return pump(); });
        return pump().catch((e) => ({ t: "", e: (e !== null && typeof e === "object" && typeof e.name === "string")
            ? e.name.slice(0, 64) : "Error" })); }
        catch (e) { return Promise.resolve({ t: "", e: "Error" }); } }""",
)
private external fun transformed(text: String, mode: Int, maxSize: Double): Promise<JsAny>

@JsFun("(outcome) => outcome.e")
private external fun failureOf(outcome: JsAny): String?

@JsFun("(outcome) => outcome.t")
private external fun textOf(outcome: JsAny): String
