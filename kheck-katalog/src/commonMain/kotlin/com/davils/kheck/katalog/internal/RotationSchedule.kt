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

import com.davils.kheck.katalog.rotation.RotationInterval
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal class RotationSchedule(private val interval: RotationInterval, private val zone: TimeZone) {
    fun next(now: Instant): Instant {
        val local = now.toLocalDateTime(zone)
        return when (interval) {
            RotationInterval.Daily -> {
                local.date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone)
            }

            RotationInterval.Hourly -> {
                LocalDateTime(local.date, LocalTime(hour = local.hour, minute = 0))
                    .toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE) +
                    1.hours
            }
        }
    }
}
