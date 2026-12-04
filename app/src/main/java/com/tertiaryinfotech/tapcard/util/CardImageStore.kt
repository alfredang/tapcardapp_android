package com.tertiaryinfotech.tapcard.util

import android.content.Context
import java.io.File

/**
 * Photos of scanned business cards, one per contact (keyed by contact id).
 *
 * The server keeps the account's copy (`/api/mobile/contacts/{id}/card-image`)
 * so a photo follows the user to any phone and shows on the web CRM; this is
 * the copy on the phone, for offline use and fast thumbnails. Alongside each
 * photo it remembers the server's `cardImageAt` it matches, so a changed photo
 * is downloaded again, and which photos still have to be uploaded (a failed
 * upload is kept here and retried on the next sync).
 */
class CardImageStore(context: Context) {

    private val dir = File(context.filesDir, "CardImages").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("TapcardCardImages", Context.MODE_PRIVATE)

    fun file(id: String): File? = fileFor(id).takeIf { id.isNotBlank() && it.exists() }

    fun has(id: String): Boolean = file(id) != null

    fun read(id: String): ByteArray? = file(id)?.let { runCatching { it.readBytes() }.getOrNull() }

    fun save(id: String, jpeg: ByteArray) {
        if (id.isBlank()) return
        runCatching { fileFor(id).writeBytes(jpeg) }
    }

    fun delete(id: String) {
        if (id.isBlank()) return
        fileFor(id).delete()
        prefs.edit().remove(STAMP + id).apply()
        clearUpload(id)
    }

    /** The server's `cardImageAt` the local copy matches, or "" when unknown. */
    fun stamp(id: String): String = prefs.getString(STAMP + id, "").orEmpty()

    fun setStamp(id: String, cardImageAt: String) {
        prefs.edit().putString(STAMP + id, cardImageAt).apply()
    }

    /** Photos saved here that the server doesn't have yet. */
    fun pendingUploads(): Set<String> = prefs.getStringSet(UPLOADS, emptySet()).orEmpty().toSet()

    fun markUpload(id: String) {
        prefs.edit().putStringSet(UPLOADS, pendingUploads() + id).apply()
    }

    fun clearUpload(id: String) {
        val now = pendingUploads()
        if (id in now) prefs.edit().putStringSet(UPLOADS, now - id).apply()
    }

    /** Sign-out: other people's card photos leave this phone (the server keeps them). */
    fun clearAll() {
        dir.listFiles()?.forEach { it.delete() }
        prefs.edit().clear().apply()
    }

    private fun fileFor(id: String): File {
        val safe = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifEmpty { "card" }
        return File(dir, "$safe.jpg")
    }

    companion object {
        /** Holds a scanned card's photo while its contact waits on sign-in. */
        const val PENDING_ID = "pending"
        private const val STAMP = "at."
        private const val UPLOADS = "uploads"
    }
}
