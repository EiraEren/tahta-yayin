package com.eira.tahtayayin

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Olusan PDF'i WhatsApp vb. ile paylasmak icin minik dosya saglayici. */
class DosyaSaglayici : ContentProvider() {
    companion object {
        const val YETKI = "com.eira.tahtayayin.dosya"
        fun uri(ad: String): Uri = Uri.parse("content://$YETKI/$ad")
        fun klasor(ctx: android.content.Context) = File(ctx.cacheDir, "paylas").apply { mkdirs() }
    }

    override fun onCreate() = true

    private fun dosya(uri: Uri): File {
        val ad = uri.lastPathSegment ?: throw FileNotFoundException()
        if (ad.contains('/') || ad.contains("..")) throw FileNotFoundException()
        return File(klasor(context!!), ad)
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(dosya(uri), ParcelFileDescriptor.MODE_READ_ONLY)

    override fun getType(uri: Uri) = "application/pdf"

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val f = dosya(uri)
        val c = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        c.addRow(arrayOf<Any>(f.name, f.length()))
        return c
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
