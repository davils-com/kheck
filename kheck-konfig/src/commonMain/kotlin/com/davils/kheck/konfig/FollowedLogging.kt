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

package com.davils.kheck.konfig

import com.davils.kheck.core.Closure
import com.davils.kheck.core.Logging
import com.davils.kheck.konfig.settings.LoggingSettings
import com.davils.konfig.store.Config
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A logging that follows its configuration file, as [com.davils.konfig.store.ConfigStore.logging] returns it.
 *
 * @property logging the running logging; hand out its loggers.
 * @property config the open configuration `logging` of konfig, such as for [Config.reload] or [Config.update].
 * @param job follows the configuration.
 * @since 2.0.0
 */
public class FollowedLogging internal constructor(
    public val logging: Logging,
    public val config: Config<LoggingSettings>,
    private val job: Job,
) {
    /**
     * Stops following the configuration, closes the logging, waiting at most [timeout] for its sinks, and closes the
     * configuration; closing again only closes what is still open.
     *
     * @param timeout the longest wait for the sinks; 5 seconds by default.
     * @return how the logging closed.
     * @since 2.0.0
     */
    public suspend fun close(timeout: Duration = 5.seconds): Closure {
        job.cancelAndJoin()
        val closure = logging.close(timeout)
        config.close()
        return closure
    }

    /**
     * Shows the logging and the configuration.
     *
     * @return the logging as text.
     * @since 2.0.0
     */
    override fun toString(): String = "FollowedLogging(logging=$logging, isFollowing=${job.isActive})"
}
