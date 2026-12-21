package com.fountainpdl.monopoly.engine

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the saved-games list shows for one game. */
@Serializable
data class SaveMeta(val id: String, val updatedAt: Long, val title: String, val subtitle: String)

@Serializable
private data class SaveFile(val meta: SaveMeta, val state: GameState)

/**
 * Saved games as plain JSON files in a folder, one file per game. Each write goes to a temporary
 * file first and is then renamed into place, so a crash or a killed app can never leave a
 * half-written save behind. Corrupt files are ignored rather than crashing the list.
 */
class SaveStore(private val dir: File, private val maxSaves: Int = 10) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        dir.mkdirs()
    }

    private fun fileFor(id: String) = File(dir, "$id.json")

    fun save(id: String, state: GameState, title: String, subtitle: String, now: Long = System.currentTimeMillis()) {
        val text = json.encodeToString(SaveFile.serializer(), SaveFile(SaveMeta(id, now, title, subtitle), state))
        val target = fileFor(id)
        val tmp = File(dir, "$id.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            target.writeText(text)
            tmp.delete()
        }
        prune()
    }

    fun load(id: String): GameState? = read(fileFor(id))?.state

    /** Newest first. */
    fun list(): List<SaveMeta> =
        (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .mapNotNull { read(it)?.meta }
            .sortedByDescending { it.updatedAt }

    fun delete(id: String) {
        fileFor(id).delete()
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun read(f: File): SaveFile? = try {
        json.decodeFromString(SaveFile.serializer(), f.readText())
    } catch (e: Exception) {
        null
    }

    private fun prune() {
        val all = list()
        if (all.size > maxSaves) all.drop(maxSaves).forEach { delete(it.id) }
    }
}
