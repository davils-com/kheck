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

package com.davils.kheck.konfig.internal.serializer

import com.davils.kheck.core.mask.Mask

internal object MaskSerializer : TextSerializer<Mask>(
    serialName = "com.davils.kheck.konfig.Mask",
    expected = "full, hash, remove, partial:<start>:<end> or fixed:<text>",
) {
    private val constants: Map<String, Mask> = mapOf("full" to Mask.Full, "hash" to Mask.Hash, "remove" to Mask.Remove)

    override fun parsed(text: String): Mask? {
        val fixed = text.removePrefixOrNull(FIXED_PREFIX)?.let(Mask::Fixed)
        val kept = text.removePrefixOrNull(PARTIAL_PREFIX).orEmpty()
        val parts = kept.split(SEPARATOR)
        val counts = parts.mapNotNull(String::toIntOrNull)
        val partial = counts
            .takeIf { kept -> kept.size == 2 && parts.size == 2 }
            ?.let { kept -> Mask.Partial(keepStart = kept[0], keepEnd = kept[1]) }
        return constants[text] ?: fixed ?: partial
    }

    override fun written(value: Mask): String = when (value) {
        Mask.Full -> "full"
        Mask.Hash -> "hash"
        Mask.Remove -> "remove"
        is Mask.Partial -> "$PARTIAL_PREFIX${value.keepStart}$SEPARATOR${value.keepEnd}"
        is Mask.Fixed -> FIXED_PREFIX + value.replacement
    }
}
