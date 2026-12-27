package io.github.sameer745288.zorlift.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** The places where the user can keep a file, such as the files on the phone. */
internal interface Documents {
    @Throws(IOException::class)
    fun write(uri: String): OutputStream

    @Throws(IOException::class)
    fun read(uri: String): InputStream

    fun delete(uri: String)
}

internal class PickedDocuments(
    private val resolver: ContentResolver,
) : Documents {
    /** Cuts off what is left of a longer file with the same name. */
    override fun write(uri: String): OutputStream =
        resolver.openOutputStream(Uri.parse(uri), "wt") ?: throw IOException("Cannot write $uri")

    override fun read(uri: String): InputStream =
        resolver.openInputStream(Uri.parse(uri)) ?: throw IOException("Cannot read $uri")

    override fun delete(uri: String) {
        try {
            DocumentsContract.deleteDocument(resolver, Uri.parse(uri))
        } catch (_: Exception) {
            // Not every place can delete. The user has already been told that there is no file.
        }
    }
}
