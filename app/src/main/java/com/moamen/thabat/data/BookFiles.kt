package com.moamen.thabat.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads book PDFs into app storage and resolves where a book's PDF lives. */
object BookFiles {
    private val hindawiId = Regex("""(?:safahat|hindawi)\.org/books/(\d+)""")

    /** Direct PDF link for a book: Hindawi/Safahat books by id, or a link that already ends in .pdf. */
    fun pdfUrl(book: Book): String? {
        hindawiId.find(book.url)?.let { return "https://downloads.hindawi.org/books/${it.groupValues[1]}.pdf" }
        return book.url.takeIf { it.lowercase().substringBefore('?').endsWith(".pdf") }
    }

    private fun fileFor(context: Context, bookId: Long) = File(File(context.filesDir, "books"), "$bookId.pdf")

    /** Downloads the PDF; reports progress (bytes so far, total or -1). Returns the saved file path. */
    suspend fun download(context: Context, book: Book, url: String, onProgress: (Long, Long) -> Unit): String =
        withContext(Dispatchers.IO) {
            val target = fileFor(context, book.id)
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${book.id}.part")
            // HttpURLConnection follows https → https redirects on its own.
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Thabat/1.0 (Android)")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                connection.disconnect()
                throw IllegalStateException("الموقع رد بكود $code")
            }
            try {
                val total = connection.contentLengthLong
                connection.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        var lastReport = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            done += n
                            if (done - lastReport > 256 * 1024) {
                                lastReport = done
                                withContext(Dispatchers.Main) { onProgress(done, total) }
                            }
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            val head = temp.inputStream().use { s -> ByteArray(5).also { s.read(it) } }
            if (String(head, Charsets.US_ASCII) != "%PDF-") {
                temp.delete()
                throw IllegalStateException("الملف اللي اتنزل مش PDF")
            }
            if (target.exists()) target.delete()
            temp.renameTo(target)
            target.absolutePath
        }

    /** Keeps read access to a PDF the user picked from their phone. */
    fun keepAccess(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
        }
    }

    fun deleteLocal(context: Context, book: Book) {
        val path = book.localPath ?: return
        if (!path.startsWith("content://")) File(path).delete()
    }

    fun open(context: Context, path: String): ParcelFileDescriptor? = try {
        if (path.startsWith("content://")) context.contentResolver.openFileDescriptor(Uri.parse(path), "r")
        else ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
    } catch (e: Exception) {
        null
    }
}

/** Thread-safe page rendering over Android's PdfRenderer (it can open only one page at a time). */
class PdfDocument(private val fd: ParcelFileDescriptor) {
    private val renderer = PdfRenderer(fd)
    private val mutex = Mutex()
    private var closed = false

    val pageCount: Int get() = renderer.pageCount

    suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (closed || index !in 0 until renderer.pageCount) return@withLock null
            val page = renderer.openPage(index)
            try {
                val w = widthPx.coerceIn(200, 2000)
                val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            } finally {
                page.close()
            }
        }
    }

    /** Page height divided by width, used to size placeholders before a page is drawn. */
    suspend fun ratio(index: Int): Float = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (closed || index !in 0 until renderer.pageCount) return@withLock 1.414f
            val page = renderer.openPage(index)
            try {
                page.height.toFloat() / page.width
            } finally {
                page.close()
            }
        }
    }

    suspend fun close() = mutex.withLock {
        if (!closed) {
            closed = true
            renderer.close()
            fd.close()
        }
    }
}
