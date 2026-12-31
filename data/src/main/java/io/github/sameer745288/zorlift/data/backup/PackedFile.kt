package io.github.sameer745288.zorlift.data.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeToSequence
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/** One file of a backup. It stays packed, because years of training and food do not fit into memory unpacked. */
internal class PackedFile(
    private val packed: ByteArray,
    /** Of what is in it. */
    val sha256: String,
) {
    fun open(): InputStream = InflaterInputStream(packed.inputStream())

    fun readText(): String = open().use { it.readBytes() }.decodeToString()
}

internal inline fun packFile(write: (OutputStream) -> Unit): PackedFile {
    val digest = MessageDigest.getInstance("SHA-256")
    val packed = ByteArrayOutputStream()
    val deflater = Deflater(Deflater.BEST_SPEED)
    try {
        DigestOutputStream(DeflaterOutputStream(packed, deflater), digest).use { write(it) }
    } finally {
        deflater.end()
    }
    return PackedFile(packed.toByteArray(), digest.digest().toHex())
}

/** The rows of one table. Each pass reads them from the packed file again, one at a time. */
internal class PackedRows(
    private val file: PackedFile,
    override val size: Int,
) : AbstractCollection<JsonObject>() {
    override fun iterator(): Iterator<JsonObject> = file.rows()

    override fun equals(other: Any?): Boolean = other is PackedRows && file.sha256 == other.file.sha256

    override fun hashCode(): Int = file.sha256.hashCode()
}

/** Throws a SerializationException where the file is not a list of objects. */
@OptIn(ExperimentalSerializationApi::class)
internal fun PackedFile.rows(): Iterator<JsonObject> =
    iterator {
        open().use {
            yieldAll(BackupJson.decodeToSequence(it, JsonObject.serializer(), DecodeSequenceMode.ARRAY_WRAPPED))
        }
    }
