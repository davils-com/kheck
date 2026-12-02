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

package com.davils.kheck.katalog

import com.davils.katalog.core.file.FileFailure
import com.davils.kheck.core.integrity.IntegrityReport
import com.davils.kheck.katalog.fixture.ACTIVE
import com.davils.kheck.katalog.retention.RetentionBuilder
import com.davils.kheck.katalog.retention.RetentionConfiguration
import com.davils.kheck.katalog.rotation.RotationBuilder
import com.davils.kheck.katalog.rotation.RotationConfiguration
import com.davils.kheck.katalog.rotation.RotationInterval
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.kibibytes
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

private const val LEVEL: Int = 3
private const val SEQUENCE: Long = 2L
private const val OTHER_SEQUENCE: Long = 3L
private const val LIMIT: Long = 1L
private val TAMPERED: IntegrityReport = IntegrityReport.Tampered(SEQUENCE)

class ValuesTest : FunSpec({
    test("durabilities compare by value and show themselves") {
        val interval = Durability.Interval(1.seconds)

        interval shouldBe Durability.Interval(1.seconds)
        interval shouldNotBe Durability.Interval(2.seconds)
        interval.hashCode() shouldBe 1.seconds.hashCode()
        interval.toString() shouldBe "Interval(1s)"
        interval shouldNotBe Durability.OnClose
        Durability.EachBatch.toString() shouldBe "EachBatch"
        Durability.OnClose.toString() shouldBe "OnClose"
    }

    test("compressions compare by value and show themselves") {
        val gzip = LogCompression.Gzip(LEVEL)

        LogCompression.Gzip() shouldBe LogCompression.Gzip(LogCompression.Gzip.DEFAULT_LEVEL)
        gzip shouldNotBe LogCompression.Gzip(LogCompression.Gzip.MIN_LEVEL)
        gzip.hashCode() shouldBe LEVEL
        gzip.toString() shouldBe "Gzip(level=3)"
        gzip shouldNotBe LogCompression.None
        LogCompression.None.toString() shouldBe "None"
    }

    test("verifications compare by value and show themselves") {
        val verified = LogVerification.Verified(TAMPERED)
        val unreadable = LogVerification.Unreadable(ACTIVE, FileFailure.NotFound)
        val unchecked = LogVerification.Unchecked(ACTIVE, LIMIT)

        verified shouldBe LogVerification.Verified(TAMPERED)
        verified shouldNotBe LogVerification.Verified(IntegrityReport.Tampered(OTHER_SEQUENCE))
        verified.hashCode() shouldBe LogVerification.Verified(TAMPERED).hashCode()
        verified shouldNotBe TAMPERED
        unreadable shouldNotBe ACTIVE
        unchecked shouldNotBe ACTIVE
        verified.toString() shouldBe "Verified($TAMPERED)"
        unreadable shouldBe LogVerification.Unreadable(ACTIVE, FileFailure.NotFound)
        unreadable shouldNotBe unchecked
        unreadable.hashCode() shouldBe LogVerification.Unreadable(ACTIVE, FileFailure.NotFound).hashCode()
        unreadable.toString() shouldBe "Unreadable(logs://app/app.log, ${FileFailure.NotFound})"
        unchecked.hashCode() shouldBe LogVerification.Unchecked(ACTIVE, LIMIT).hashCode()
        unchecked shouldNotBe LogVerification.Unchecked(ACTIVE, LIMIT + 1)
    }

    test("rotations compare by value and show themselves") {
        val rotation = rotationOf(maxSize = 2.kibibytes, interval = RotationInterval.Hourly)
        val unbounded = rotationOf(maxSize = null, interval = null)

        rotation shouldBe rotationOf(maxSize = 2.kibibytes, interval = RotationInterval.Hourly)
        rotation.hashCode() shouldBe rotationOf(maxSize = 2.kibibytes, interval = RotationInterval.Hourly).hashCode()
        rotation shouldNotBe unbounded
        rotation shouldNotBe TAMPERED
        rotation.toString() shouldBe
            "RotationConfiguration(maxSize=2 KiB, interval=Hourly, zone=UTC, isRotatedOnStart=false)"
        unbounded.toString() shouldBe
            "RotationConfiguration(maxSize=none, interval=none, zone=UTC, isRotatedOnStart=false)"
    }

    test("retentions compare by value and show themselves") {
        val retention = retentionOf(maxFiles = RetentionBuilder.DEFAULT_MAX_FILES, maxTotalSize = 4.kibibytes)
        val unlimited = retentionOf(maxFiles = null, maxTotalSize = null)

        retention shouldBe retentionOf(maxFiles = RetentionBuilder.DEFAULT_MAX_FILES, maxTotalSize = 4.kibibytes)
        retention.hashCode() shouldBe
            retentionOf(maxFiles = RetentionBuilder.DEFAULT_MAX_FILES, maxTotalSize = 4.kibibytes).hashCode()
        retention shouldNotBe unlimited
        retention shouldNotBe TAMPERED
        retention.toString() shouldBe "RetentionConfiguration(maxFiles=30, maxAge=${30.days}, maxTotalSize=4 KiB)"
        unlimited.toString() shouldBe "RetentionConfiguration(maxFiles=none, maxAge=none, maxTotalSize=none)"
    }
})

private fun rotationOf(maxSize: DataSize?, interval: RotationInterval?): RotationConfiguration {
    val builder = RotationBuilder()
    builder.maxSize = maxSize
    builder.interval = interval
    builder.zone = TimeZone.UTC
    return builder.build()
}

private fun retentionOf(maxFiles: Int?, maxTotalSize: DataSize?): RetentionConfiguration {
    val builder = RetentionBuilder()
    builder.maxFiles = maxFiles
    builder.maxTotalSize = maxTotalSize
    builder.maxAge = RetentionBuilder.DEFAULT_MAX_AGE.takeIf { maxFiles != null }
    return builder.build()
}
