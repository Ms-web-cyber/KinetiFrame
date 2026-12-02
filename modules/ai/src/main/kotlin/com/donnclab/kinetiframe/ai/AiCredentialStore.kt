// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai

/**
 * Where provider keys live. The app backs this with Android Keystore-encrypted preferences; tests
 * use an in-memory map. Nothing below the app layer knows which one is in use.
 */
interface AiCredentialStore {
    fun load(): AiCredentials
    fun save(credentials: AiCredentials)
}
