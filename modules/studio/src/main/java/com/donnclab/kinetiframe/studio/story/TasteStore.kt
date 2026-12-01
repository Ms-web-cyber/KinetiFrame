// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import com.donnclab.kinetiframe.data.storage.DurableFile
import com.donnclab.kinetiframe.director.story.TasteProfile
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The persistent taste memory behind "the studio learns from my edits". It is one small JSON file
 * next to the projects; a corrupt or newer file falls back to defaults rather than blocking the
 * story screen.
 */
class TasteStore(directory: File) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }
    private val file = File(directory.apply(File::mkdirs), "taste.json")

    fun load(): TasteProfile {
        val text = file.takeIf(File::isFile)?.readText().orEmpty().ifBlank { return TasteProfile() }
        return runCatching { json.decodeFromString(TasteProfile.serializer(), text) }.getOrDefault(TasteProfile())
    }

    fun save(profile: TasteProfile) {
        DurableFile.write(file) { output ->
            output.write(json.encodeToString(TasteProfile.serializer(), profile).toByteArray(Charsets.UTF_8))
        }
    }
}
