package com.milmargens.sim

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class AppPreferences(
    val darkTheme: Boolean = false,
    val languagePt: Boolean = true,
    val textScale: Float = 1.0f,
    val reduceMotion: Boolean = false,
    val audioEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lightMode: LightMode = LightMode.AUTO_CYCLE
)

@Serializable
data class SavedWorldSummary(
    val worldId: String,
    val worldName: String,
    val cityName: String,
    val mode: GameMode,
    val geoFormat: GeoFormat,
    val era: Int,
    val day: Int,
    val population: Int,
    val treasury: Int,
    val savedAtMs: Long,
    val parentWorldId: String? = null
)

class WorldStorage(context: Context) {
    private val rootDir = File(context.filesDir, "mil_margens_v2").apply { mkdirs() }
    private val worldsDir = File(rootDir, "worlds").apply { mkdirs() }
    private val prefsFile = File(rootDir, "prefs.json")
    private val codexFile = File(rootDir, "codex.json")
    private val branchesFile = File(rootDir, "branches.json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun loadPrefs(): AppPreferences = runCatching {
        if (prefsFile.exists()) json.decodeFromString<AppPreferences>(prefsFile.readText())
        else AppPreferences()
    }.getOrDefault(AppPreferences())

    fun savePrefs(prefs: AppPreferences) {
        writeAtomically(prefsFile, json.encodeToString(prefs))
    }

    fun loadCodex(): Set<String> = runCatching {
        if (codexFile.exists()) json.decodeFromString<List<String>>(codexFile.readText()).toSet()
        else emptySet()
    }.getOrDefault(emptySet())

    fun saveCodex(ids: Set<String>) {
        writeAtomically(codexFile, json.encodeToString(ids.toList()))
    }

    fun loadBranches(): List<BranchComparisonSummary> = runCatching {
        if (branchesFile.exists()) json.decodeFromString<List<BranchComparisonSummary>>(branchesFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    fun saveBranchSummary(summary: BranchComparisonSummary) {
        val current = loadBranches().filterNot { it.id == summary.id }
        writeAtomically(branchesFile, json.encodeToString((listOf(summary) + current).take(20)))
    }

    fun saveWorld(snapshot: WorldSnapshot) {
        val file = File(worldsDir, "${snapshot.worldId}.json")
        writeAtomically(file, json.encodeToString(snapshot))
    }

    fun loadWorld(worldId: String): WorldSnapshot? = runCatching {
        val file = File(worldsDir, "$worldId.json")
        if (!file.exists()) return null
        val decoded = json.decodeFromString<WorldSnapshot>(file.readText())
        // Non-destructive protection against future schema versions (Q17)
        if (decoded.schemaVersion > SAVE_SCHEMA_VERSION) return null
        decoded
    }.getOrNull()

    fun listSavedWorlds(): List<SavedWorldSummary> {
        val files = worldsDir.listFiles { f -> f.extension == "json" } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching {
                val w = json.decodeFromString<WorldSnapshot>(file.readText())
                SavedWorldSummary(
                    worldId = w.worldId,
                    worldName = w.worldName,
                    cityName = w.cityName,
                    mode = w.mode,
                    geoFormat = w.geoFormat,
                    era = w.era,
                    day = w.day,
                    population = w.livingResidents().size,
                    treasury = w.treasury,
                    savedAtMs = file.lastModified(),
                    parentWorldId = w.parentWorldId
                )
            }.getOrNull()
        }.sortedByDescending { it.savedAtMs }
    }

    fun deleteWorld(worldId: String) {
        File(worldsDir, "$worldId.json").delete()
    }

    fun exportWorldJson(snapshot: WorldSnapshot): String = json.encodeToString(snapshot)

    fun importWorldJson(raw: String): WorldSnapshot? = runCatching {
        val decoded = json.decodeFromString<WorldSnapshot>(raw)
        if (decoded.schemaVersion > SAVE_SCHEMA_VERSION) null else decoded
    }.getOrNull()

    private fun writeAtomically(target: File, content: String) {
        runCatching {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(content)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }
}
