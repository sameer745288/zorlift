package io.github.sameer745288.zorlift.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest

/** The first entry in a `.zorlift` file, which is a ZIP. It lists everything else in it. */
@Serializable
data class BackupManifest(
    val formatVersion: Int,
    val databaseVersion: Int,
    val appVersion: String,
    /** UTC milliseconds. */
    val createdAt: Long,
    val files: List<BackupFile>,
    /** Null in a backup from before there were settings. */
    val settingsSha256: String? = null,
)

/** One table, saved as a JSON list with one object for each row. */
@Serializable
data class BackupFile(
    val path: String,
    val rows: Int,
    val sha256: String,
)

internal const val BACKUP_FORMAT_VERSION = 1
internal const val MANIFEST_PATH = "manifest.json"
internal const val SETTINGS_PATH = "settings.json"

/** Newer apps may add fields to the manifest without making the file unreadable. */
internal val BackupJson = Json { ignoreUnknownKeys = true }

internal fun ByteArray.sha256(): String = MessageDigest.getInstance("SHA-256").digest(this).toHex()

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
