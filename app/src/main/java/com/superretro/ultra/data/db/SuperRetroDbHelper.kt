package com.superretro.ultra.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.CheatFormat
import com.superretro.ultra.domain.model.CheatSource
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.ControlGroupId
import com.superretro.ultra.domain.model.ControlGroupTransform
import com.superretro.ultra.domain.model.ControlOrientation
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.domain.model.TouchControlLayout
import org.json.JSONObject

class SuperRetroDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE roms (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                clean_title TEXT NOT NULL,
                file_name TEXT NOT NULL,
                uri_or_path TEXT NOT NULL,
                console_id TEXT NOT NULL,
                crc32 TEXT NOT NULL,
                sha1 TEXT NOT NULL,
                file_size INTEGER NOT NULL,
                is_builtin INTEGER NOT NULL DEFAULT 0,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                last_played_ms INTEGER NOT NULL DEFAULT 0,
                parent_dir_uri TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE cheats (
                id TEXT PRIMARY KEY,
                rom_id TEXT NOT NULL,
                rom_hash TEXT NOT NULL,
                description TEXT NOT NULL,
                code TEXT NOT NULL,
                format TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 0,
                source TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_cheats_rom ON cheats(rom_id)")
        db.execSQL(
            """
            CREATE TABLE touch_layouts (
                layout_key TEXT PRIMARY KEY,
                console_id TEXT NOT NULL,
                orientation TEXT NOT NULL,
                opacity REAL NOT NULL,
                groups_json TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching {
                db.execSQL("ALTER TABLE roms ADD COLUMN parent_dir_uri TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    fun upsertRom(rom: GameRom) {
        val values = ContentValues().apply {
            put("id", rom.id)
            put("title", rom.title)
            put("clean_title", rom.cleanTitle)
            put("file_name", rom.fileName)
            put("uri_or_path", rom.uriOrPath)
            put("console_id", rom.console.id)
            put("crc32", rom.crc32)
            put("sha1", rom.sha1)
            put("file_size", rom.fileSizeBytes)
            put("is_builtin", if (rom.isBuiltin) 1 else 0)
            put("is_favorite", if (rom.isFavorite) 1 else 0)
            put("last_played_ms", rom.lastPlayedEpochMs)
            put("parent_dir_uri", rom.parentDirUri)
        }
        writableDatabase.insertWithOnConflict("roms", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllRoms(): List<GameRom> {
        val cheatCounts = mutableMapOf<String, Int>()
        readableDatabase.rawQuery(
            "SELECT rom_id, COUNT(*) FROM cheats GROUP BY rom_id",
            null
        ).use { cur ->
            while (cur.moveToNext()) {
                cheatCounts[cur.getString(0)] = cur.getInt(1)
            }
        }

        val list = mutableListOf<GameRom>()
        readableDatabase.rawQuery(
            "SELECT id, title, clean_title, file_name, uri_or_path, console_id, crc32, sha1, file_size, is_builtin, is_favorite, last_played_ms, parent_dir_uri FROM roms ORDER BY is_builtin DESC, last_played_ms DESC, title ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                list += GameRom(
                    id = id,
                    title = c.getString(1),
                    cleanTitle = c.getString(2),
                    fileName = c.getString(3),
                    uriOrPath = c.getString(4),
                    console = ConsoleSystem.fromId(c.getString(5)),
                    crc32 = c.getString(6),
                    sha1 = c.getString(7),
                    fileSizeBytes = c.getLong(8),
                    isBuiltin = c.getInt(9) == 1,
                    isFavorite = c.getInt(10) == 1,
                    lastPlayedEpochMs = c.getLong(11),
                    cheatCount = cheatCounts[id] ?: 0,
                    parentDirUri = c.getString(12)
                )
            }
        }
        return list
    }

    fun updateRomFavorite(romId: String, favorite: Boolean) {
        val cv = ContentValues().apply { put("is_favorite", if (favorite) 1 else 0) }
        writableDatabase.update("roms", cv, "id = ?", arrayOf(romId))
    }

    fun updateRomLastPlayed(romId: String, timestampMs: Long) {
        val cv = ContentValues().apply { put("last_played_ms", timestampMs) }
        writableDatabase.update("roms", cv, "id = ?", arrayOf(romId))
    }

    fun upsertCheats(entries: List<CheatEntry>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (entry in entries) {
                val cv = ContentValues().apply {
                    put("id", entry.id)
                    put("rom_id", entry.romId)
                    put("rom_hash", entry.romHash)
                    put("description", entry.description)
                    put("code", entry.code)
                    put("format", entry.format.name)
                    put("enabled", if (entry.enabled) 1 else 0)
                    put("source", entry.source.name)
                }
                db.insertWithOnConflict("cheats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getCheatsForRom(romId: String): List<CheatEntry> {
        val out = mutableListOf<CheatEntry>()
        readableDatabase.rawQuery(
            "SELECT id, rom_id, rom_hash, description, code, format, enabled, source FROM cheats WHERE rom_id = ? ORDER BY source ASC, description ASC",
            arrayOf(romId)
        ).use { c ->
            while (c.moveToNext()) {
                out += CheatEntry(
                    id = c.getString(0),
                    romId = c.getString(1),
                    romHash = c.getString(2),
                    description = c.getString(3),
                    code = c.getString(4),
                    format = runCatching { CheatFormat.valueOf(c.getString(5)) }.getOrDefault(CheatFormat.LIBRETRO_CHT),
                    enabled = c.getInt(6) == 1,
                    source = runCatching { CheatSource.valueOf(c.getString(7)) }.getOrDefault(CheatSource.MANUAL)
                )
            }
        }
        return out
    }

    fun getAllCheats(): List<CheatEntry> {
        val out = mutableListOf<CheatEntry>()
        readableDatabase.rawQuery(
            "SELECT id, rom_id, rom_hash, description, code, format, enabled, source FROM cheats ORDER BY rom_id ASC, description ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += CheatEntry(
                    id = c.getString(0),
                    romId = c.getString(1),
                    romHash = c.getString(2),
                    description = c.getString(3),
                    code = c.getString(4),
                    format = runCatching { CheatFormat.valueOf(c.getString(5)) }.getOrDefault(CheatFormat.LIBRETRO_CHT),
                    enabled = c.getInt(6) == 1,
                    source = runCatching { CheatSource.valueOf(c.getString(7)) }.getOrDefault(CheatSource.MANUAL)
                )
            }
        }
        return out
    }

    fun setCheatEnabled(cheatId: String, enabled: Boolean) {
        val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writableDatabase.update("cheats", cv, "id = ?", arrayOf(cheatId))
    }

    fun deleteCheat(cheatId: String) {
        writableDatabase.delete("cheats", "id = ?", arrayOf(cheatId))
    }

    fun saveTouchLayout(layout: TouchControlLayout) {
        val json = JSONObject()
        for ((group, tr) in layout.groups) {
            val gObj = JSONObject()
            gObj.put("x", tr.offsetXFraction.toDouble())
            gObj.put("y", tr.offsetYFraction.toDouble())
            gObj.put("s", tr.scale.toDouble())
            json.put(group.name, gObj)
        }
        val key = "${layout.consoleId}_${layout.orientation.id}"
        val cv = ContentValues().apply {
            put("layout_key", key)
            put("console_id", layout.consoleId)
            put("orientation", layout.orientation.id)
            put("opacity", layout.opacity)
            put("groups_json", json.toString())
        }
        writableDatabase.insertWithOnConflict("touch_layouts", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadTouchLayout(consoleId: String, orientation: ControlOrientation): TouchControlLayout {
        val key = "${consoleId}_${orientation.id}"
        readableDatabase.rawQuery(
            "SELECT opacity, groups_json FROM touch_layouts WHERE layout_key = ?",
            arrayOf(key)
        ).use { c ->
            if (c.moveToFirst()) {
                val opacity = c.getFloat(0).coerceIn(0.15f, 1.0f)
                val raw = c.getString(1)
                val defaults = TouchControlLayout.defaultGroups(orientation).toMutableMap()
                runCatching {
                    val obj = JSONObject(raw)
                    for (group in ControlGroupId.entries) {
                        val gObj = obj.optJSONObject(group.name) ?: continue
                        defaults[group] = ControlGroupTransform(
                            offsetXFraction = gObj.optDouble("x", defaults[group]!!.offsetXFraction.toDouble()).toFloat(),
                            offsetYFraction = gObj.optDouble("y", defaults[group]!!.offsetYFraction.toDouble()).toFloat(),
                            scale = gObj.optDouble("s", 1.0).toFloat().coerceIn(0.6f, 1.8f)
                        )
                    }
                }
                return TouchControlLayout(
                    consoleId = consoleId,
                    orientation = orientation,
                    opacity = opacity,
                    groups = defaults
                )
            }
        }
        return TouchControlLayout(consoleId = consoleId, orientation = orientation)
    }

    companion object {
        private const val DB_NAME = "superretro_ultra.db"
        private const val DB_VERSION = 2
    }
}
