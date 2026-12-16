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

internal object NativeFrames {
    private const val SYMBOL: String = "kfun:"
    private const val OFFSET: String = " + "
    private const val MEMBER: Char = '#'
    private const val PARAMETERS: Char = '('
    private const val LOCATION: String = " ("
    private const val LOCATION_END: String = ")"
    private const val CONSTRUCTOR: String = "<init>"
    private const val SEPARATOR: Char = ':'
    private const val DIRECTORY: Char = '/'
    private const val WINDOWS_DIRECTORY: Char = '\\'

    fun parsed(trace: Array<String>): List<LogFrame> {
        val frames = trace.mapNotNull(::frameOf)
        return frames.dropWhile { frame -> frame.methodName == CONSTRUCTOR }
    }

    fun frameOf(line: String): LogFrame? {
        val start = line.indexOf(SYMBOL)
        if (start < 0) return null
        val symbol = line.substring(start + SYMBOL.length).substringBefore(OFFSET)
        val member = symbol.substringAfter(MEMBER).substringBefore(PARAMETERS)
        val location = line.substringAfterLast(LOCATION, missingDelimiterValue = "").removeSuffix(LOCATION_END)
        val position = location.substringBeforeLast(SEPARATOR, missingDelimiterValue = "")
        val path = position.substringBeforeLast(SEPARATOR, missingDelimiterValue = "")
        val file = path.substringAfterLast(DIRECTORY).substringAfterLast(WINDOWS_DIRECTORY)
        return LogFrame(
            className = symbol.substringBefore(MEMBER, missingDelimiterValue = ""),
            methodName = member,
            fileName = file.ifEmpty { null },
            lineNumber = position.substringAfterLast(SEPARATOR).toIntOrNull() ?: LogFrame.UNKNOWN_LINE,
        )
    }
}
