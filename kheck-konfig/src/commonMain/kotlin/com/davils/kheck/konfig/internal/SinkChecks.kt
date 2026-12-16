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

import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.settings.SinkSettings
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.Limits

internal fun ValidationScope.checkSink(sink: SinkSettings) {
    each(sink::markers, sink.markers) { marker ->
        val isValid = marker.isNotBlank() && marker.length <= Limits.MAX_NAME_LENGTH
        if (!isValid) fail(message = "must not be blank or too long", code = SettingsViolationCodes.INVALID_MARKER)
    }
    nested(sink::format, sink.format)
    nested(sink::integrity, sink.integrity)
}
