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

import com.davils.konfig.core.secret.Secret
import com.davils.krypt.core.SecretBytes
import com.davils.krypt.primitive.key.SecretKey

internal object KeyMaterial {
    const val SHORT: String = "must have at least 16 bytes"

    private const val MIN_BYTES: Int = 16

    fun isShort(secret: Secret): Boolean = secret.reveal().encodeToByteArray().size < MIN_BYTES

    fun keyOf(secret: Secret): SecretKey {
        val bytes = secret.reveal().encodeToByteArray()
        try {
            return SecretBytes.copyOf(bytes).use(SecretKey::of)
        } finally {
            bytes.fill(0)
        }
    }
}
