package com.milmargens.sim

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class AppPreferences(
    val darkTheme: Boolean = false,
    val languagePt: Boolean = true,
    val textScale: Float = 1.0f,
    val reduceMotion: Boolean = false,
    val audioEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lightMode: LightMode = LightMode.AUTO_CYCLE,
    val musicVolume: Float = 0.65f,
    val ambienceVolume: Float = 0.70f,
    val sfxVolume: Float = 0.85f,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val leftHandedLandscape: Boolean = false,
    val leftHandedPortrait: Boolean = false,
    val colorblindProfile: String = "STANDARD",
    val highContrast: Boolean = false,
    val cameraSensitivity: Float = 1.0f,
    val invertCameraPan: Boolean = false,
    val tapOnlyPaint: Boolean = false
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

/**
 * Fast local SQLite metadata index for instant Hub listing, A/B Timeline Comparator queries,
 * and permanent Códice tracking, paired with atomic GZIP-compressed world snapshots.
 */
private class WorldIndexDb(context: Context) : SQLiteOpenHelper(context, "mil_margens_index.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS worlds (
                world_id TEXT PRIMARY KEY,
                world_name TEXT NOT NULL,
                city_name TEXT NOT NULL,
                mode TEXT NOT NULL,
                geo_format TEXT NOT NULL,
                era INTEGER NOT NULL,
                day INTEGER NOT NULL,
                population INTEGER NOT NULL,
                treasury INTEGER NOT NULL,
                saved_at_ms INTEGER NOT NULL,
                parent_world_id TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS branches (
                id TEXT PRIMARY KEY,
                payload_json TEXT NOT NULL,
                saved_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS codex (
                entry_id TEXT PRIMARY KEY,
                unlocked_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }
}

class WorldStorage(context: Context) {
    private val rootDir = File(context.filesDir, "mil_margens_v2").apply { mkdirs() }
    private val worldsDir = File(rootDir, "worlds").apply { mkdirs() }
    private val prefsFile = File(rootDir, "prefs.json")
    private val legacyCodexFile = File(rootDir, "codex.json")
    private val legacyBranchesFile = File(rootDir, "branches.json")
    private val dbHelper = WorldIndexDb(context.applicationContext)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    init {
        migrateLegacyFilesIfNeeded()
    }

    fun loadPrefs(): AppPreferences = runCatching {
        if (prefsFile.exists()) json.decodeFromString<AppPreferences>(prefsFile.readText())
        else AppPreferences()
    }.getOrDefault(AppPreferences())

    fun savePrefs(prefs: AppPreferences) {
        writeTextAtomically(prefsFile, json.encodeToString(prefs))
    }

    fun loadCodex(): Set<String> = runCatching {
        val result = mutableSetOf<String>()
        dbHelper.readableDatabase.rawQuery("SELECT entry_id FROM codex", null).use { c ->
            while (c.moveToNext()) result += c.getString(0)
        }
        result
    }.getOrDefault(emptySet())

    fun saveCodex(ids: Set<String>) {
        runCatching {
            val db = dbHelper.writableDatabase
            val now = System.currentTimeMillis()
            db.beginTransaction()
            try {
                for (id in ids) {
                    val cv = ContentValues().apply {
                        put("entry_id", id)
                        put("unlocked_at_ms", now)
                    }
                    db.insertWithOnConflict("codex", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun loadBranches(): List<BranchComparisonSummary> = runCatching {
        val out = mutableListOf<BranchComparisonSummary>()
        dbHelper.readableDatabase.rawQuery(
            "SELECT payload_json FROM branches ORDER BY saved_at_ms DESC LIMIT 24",
            null
        ).use { c ->
            while (c.moveToNext()) {
                runCatching { json.decodeFromString<BranchComparisonSummary>(c.getString(0)) }
                    .getOrNull()?.let { out += it }
            }
        }
        out
    }.getOrDefault(emptyList())

    fun saveBranchSummary(summary: BranchComparisonSummary) {
        runCatching {
            val cv = ContentValues().apply {
                put("id", summary.id)
                put("payload_json", json.encodeToString(summary))
                put("saved_at_ms", summary.savedAtMs)
            }
            dbHelper.writableDatabase.insertWithOnConflict("branches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    @Synchronized
    fun saveWorld(snapshot: WorldSnapshot) {
        val gzFile = File(worldsDir, "${snapshot.worldId}.json.gz")
        val backupFile = File(worldsDir, "${snapshot.worldId}.bak.gz")
        val payload = json.encodeToString(snapshot)
        if (!writeGzipAtomically(gzFile, backupFile, payload)) return

        // Remove legacy uncompressed file if present to save disk space
        val legacyFile = File(worldsDir, "${snapshot.worldId}.json")
        if (legacyFile.exists()) legacyFile.delete()

        upsertWorldIndex(snapshot, System.currentTimeMillis())
    }

    fun loadWorld(worldId: String): WorldSnapshot? {
        val gzFile = File(worldsDir, "$worldId.json.gz")
        val bakFile = File(worldsDir, "$worldId.bak.gz")
        val legacyFile = File(worldsDir, "$worldId.json")

        return readGzipSnapshot(gzFile)
            ?: readGzipSnapshot(bakFile)
            ?: readPlainSnapshot(legacyFile)
    }

    fun listSavedWorlds(): List<SavedWorldSummary> {
        val indexed = runCatching {
            val list = mutableListOf<SavedWorldSummary>()
            dbHelper.readableDatabase.rawQuery(
                "SELECT world_id, world_name, city_name, mode, geo_format, era, day, population, treasury, saved_at_ms, parent_world_id FROM worlds ORDER BY saved_at_ms DESC",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val wid = c.getString(0)
                    val exists = File(worldsDir, "$wid.json.gz").exists() ||
                        File(worldsDir, "$wid.json").exists() ||
                        File(worldsDir, "$wid.bak.gz").exists()
                    if (!exists) continue
                    val mode = runCatching { GameMode.valueOf(c.getString(3)) }.getOrDefault(GameMode.FREE_SANDBOX)
                    val geo = runCatching { GeoFormat.valueOf(c.getString(4)) }.getOrDefault(GeoFormat.VALLEY)
                    list += SavedWorldSummary(
                        worldId = wid,
                        worldName = c.getString(1),
                        cityName = c.getString(2),
                        mode = mode,
                        geoFormat = geo,
                        era = c.getInt(5),
                        day = c.getInt(6),
                        population = c.getInt(7),
                        treasury = c.getInt(8),
                        savedAtMs = c.getLong(9),
                        parentWorldId = c.getString(10)
                    )
                }
            }
            list
        }.getOrDefault(emptyList())

        val known = indexed.mapTo(HashSet()) { it.worldId }
        val files = worldsDir.listFiles { file -> file.name.endsWith(".json.gz") || file.name.endsWith(".bak.gz") ||
            file.extension == "json" } ?: return indexed
        val rebuilt = files.sortedByDescending { it.lastModified() }.mapNotNull { file ->
            val wid = file.name.removeSuffix(".json.gz").removeSuffix(".bak.gz").removeSuffix(".json")
            if (!known.add(wid)) return@mapNotNull null
            val w = loadWorld(wid) ?: return@mapNotNull null
            upsertWorldIndex(w, file.lastModified())
            SavedWorldSummary(
                worldId = w.worldId,
                worldName = w.worldName,
                cityName = w.displayTitle("Atlas"),
                mode = w.mode,
                geoFormat = w.geoFormat,
                era = w.era,
                day = w.day,
                population = w.totalLivingPopulation(),
                treasury = if (w.isObserving && w.residents.isEmpty()) w.neighbors.sumOf { it.treasury } else w.treasury,
                savedAtMs = file.lastModified(),
                parentWorldId = w.parentWorldId
            )
        }
        return (indexed + rebuilt).sortedByDescending { it.savedAtMs }
    }

    fun deleteWorld(worldId: String) {
        File(worldsDir, "$worldId.json.gz").delete()
        File(worldsDir, "$worldId.bak.gz").delete()
        File(worldsDir, "$worldId.json").delete()
        runCatching {
            dbHelper.writableDatabase.delete("worlds", "world_id = ?", arrayOf(worldId))
        }
    }

    fun exportWorldJson(snapshot: WorldSnapshot): String = json.encodeToString(snapshot)

    fun importWorldJson(raw: String): WorldSnapshot? = runCatching {
        decodeWorld(raw)
    }.getOrNull()

    private fun upsertWorldIndex(w: WorldSnapshot, savedAtMs: Long) {
        runCatching {
            val cv = ContentValues().apply {
                put("world_id", w.worldId)
                put("world_name", w.worldName)
                put("city_name", w.displayTitle("Atlas"))
                put("mode", w.mode.name)
                put("geo_format", w.geoFormat.name)
                put("era", w.era)
                put("day", w.day)
                put("population", w.totalLivingPopulation())
                put("treasury", if (w.isObserving && w.residents.isEmpty()) w.neighbors.sumOf { it.treasury } else w.treasury)
                put("saved_at_ms", savedAtMs)
                put("parent_world_id", w.parentWorldId)
            }
            dbHelper.writableDatabase.insertWithOnConflict("worlds", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun readGzipSnapshot(file: File): WorldSnapshot? {
        if (!file.exists()) return null
        return runCatching {
            GZIPInputStream(BufferedInputStream(FileInputStream(file))).bufferedReader(Charsets.UTF_8).use { reader ->
                decodeWorld(reader.readText())
            }
        }.getOrNull()
    }

    private fun readPlainSnapshot(file: File): WorldSnapshot? {
        if (!file.exists()) return null
        return runCatching {
            decodeWorld(file.readText())
        }.getOrNull()
    }

    private fun decodeWorld(raw: String): WorldSnapshot? {
        val snapshot = json.decodeFromString<WorldSnapshot>(raw)
        if (snapshot.schemaVersion > SAVE_SCHEMA_VERSION ||
            !snapshot.worldId.matches(Regex("[A-Za-z0-9_-]{1,64}")) ||
            snapshot.gridSize !in listOf(CLASSIC_GRID_SIZE, LARGE_GRID_SIZE)) return null
        val cells = snapshot.gridSize * snapshot.gridSize
        val required = listOf(snapshot.elevation, snapshot.biomeIds, snapshot.moisture, snapshot.oreRichness,
            snapshot.fireTimer, snapshot.floodTimer, snapshot.frostTimer, snapshot.faunaKind)
        val optional = listOf(snapshot.forestDensity, snapshot.soilErosion, snapshot.airPollution,
            snapshot.waterPollution, snapshot.lava, snapshot.basalt)
        if (required.any { it.size != cells } || optional.any { it.isNotEmpty() && it.size != cells }) return null
        if (!snapshot.inBounds(snapshot.plazaX, snapshot.plazaY) ||
            snapshot.structures.any { !snapshot.inBounds(it.x, it.y) } ||
            snapshot.volcanoSites.any { !snapshot.inBounds(it.x, it.y) } ||
            snapshot.caravans.any { route -> route.route.any { it !in 0 until cells } }) return null
        val hourStart = snapshot.turnPhase.ordinal * SolarClock.MILLIS_PER_QUARTER
        val solarMillis = snapshot.solarMillis.coerceIn(hourStart, hourStart + SolarClock.MILLIS_PER_QUARTER - 1)
        var upgraded = snapshot.copy(
            schemaVersion = SAVE_SCHEMA_VERSION,
            solarMillis = solarMillis,
            speedMultiplier = snapshot.speedMultiplier.takeIf { it in SolarClock.speeds } ?: 1
        )
        if (upgraded.mode != GameMode.STORY) {
            if (upgraded.neighbors.any { it.residents.isEmpty() && it.population > 0 }) {
                upgraded = CivilizationEngine.initializeUnpopulated(upgraded)
            }
            if (upgraded.forestDensity.isEmpty() && upgraded.faunaGroups.isEmpty()) {
                upgraded = EcosystemEngine.populate(upgraded, false, 1f)
            }
        }
        return upgraded
    }

    private fun writeGzipAtomically(target: File, backup: File, content: String): Boolean =
        runCatching {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            GZIPOutputStream(BufferedOutputStream(FileOutputStream(tmp))).bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(content)
            }
            if (target.exists()) {
                if (backup.exists() && !backup.delete()) return false
                if (!target.renameTo(backup)) return false
            }
            if (tmp.renameTo(target)) true else {
                if (backup.exists() && !target.exists()) backup.renameTo(target)
                false
            }
        }.getOrDefault(false)

    private fun writeTextAtomically(target: File, content: String) {
        runCatching {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(content)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }

    private fun migrateLegacyFilesIfNeeded() {
        runCatching {
            if (legacyCodexFile.exists()) {
                val ids = json.decodeFromString<List<String>>(legacyCodexFile.readText()).toSet()
                if (ids.isNotEmpty()) saveCodex(ids)
                legacyCodexFile.delete()
            }
            if (legacyBranchesFile.exists()) {
                val branches = json.decodeFromString<List<BranchComparisonSummary>>(legacyBranchesFile.readText())
                branches.forEach { saveBranchSummary(it) }
                legacyBranchesFile.delete()
            }
        }
    }
}
