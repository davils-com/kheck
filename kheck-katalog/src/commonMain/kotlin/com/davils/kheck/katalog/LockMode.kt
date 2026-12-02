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

/**
 * Whether a file sink takes a lock so that no second writer, in this or another process, writes the same log.
 *
 * @since 2.0.0
 */
public enum class LockMode {
    /**
     * Takes an exclusive lock on `<file>.lock` next to the log when the sink opens and holds it until the sink
     * closes; a second writer waits at most the lock timeout and then fails, so its records go to its fallback. The
     * mount must offer locks. The default.
     *
     * @since 2.0.0
     */
    Exclusive,

    /**
     * Takes no lock: for a mount without locks, such as one whose storage only this process can reach. Two writers
     * of one log then corrupt its rotation and its integrity chain.
     *
     * @since 2.0.0
     */
    None,
}
