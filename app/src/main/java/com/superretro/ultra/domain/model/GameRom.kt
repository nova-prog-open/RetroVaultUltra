package com.superretro.ultra.domain.model

data class GameRom(
    val id: String,
    val title: String,
    val cleanTitle: String,
    val fileName: String,
    val uriOrPath: String,
    val console: ConsoleSystem,
    val crc32: String,
    val sha1: String,
    val fileSizeBytes: Long,
    val isBuiltin: Boolean = false,
    val isFavorite: Boolean = false,
    val lastPlayedEpochMs: Long = 0L,
    val cheatCount: Int = 0,
    val parentDirUri: String = ""
)
