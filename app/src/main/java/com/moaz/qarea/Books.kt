package com.moaz.qarea

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val year: String,
    val note: String
)

object Library {
    private const val BASE = "https://downloads.hindawi.org/books/"

    fun load(ctx: Context): List<Book> {
        val txt = ctx.assets.open("books.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(txt).getJSONArray("books")
        val out = ArrayList<Book>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Book(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    author = o.getString("author"),
                    year = o.optString("year", ""),
                    note = o.getString("note")
                )
            )
        }
        return out
    }

    fun pdfUrl(id: String) = BASE + id + ".pdf"
}

class BookStore(private val ctx: Context) {

    private val prefs = ctx.getSharedPreferences("qarea", Context.MODE_PRIVATE)

    private fun dir(): File = File(ctx.filesDir, "books").apply { mkdirs() }

    fun file(id: String): File = File(dir(), "$id.pdf")

    fun isDownloaded(id: String): Boolean {
        val f = file(id)
        return f.exists() && f.length() > 50_000L
    }

    fun sizeOf(id: String): Long = if (isDownloaded(id)) file(id).length() else 0L

    fun page(id: String): Int = prefs.getInt("page_$id", 0)

    fun setPage(id: String, page: Int) {
        prefs.edit().putInt("page_$id", page).apply()
    }

    fun setCount(id: String, count: Int) {
        prefs.edit().putInt("count_$id", count).apply()
    }

    fun count(id: String): Int = prefs.getInt("count_$id", 0)

    fun touch(id: String) {
        prefs.edit().putLong("opened_$id", System.currentTimeMillis()).apply()
    }

    fun lastRead(id: String): Long = prefs.getLong("opened_$id", 0L)

    fun introSeen(): Boolean = prefs.getBoolean("intro_seen", false)

    fun markIntroSeen() {
        prefs.edit().putBoolean("intro_seen", true).apply()
    }

    fun marks(id: String): Set<Int> =
        (prefs.getStringSet("marks_$id", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()

    fun toggleMark(id: String, page: Int): Boolean {
        val s = marks(id).toMutableSet()
        val added = s.add(page)
        if (!added) s.remove(page)
        prefs.edit().putStringSet("marks_$id", s.map { it.toString() }.toSet()).apply()
        return added
    }

    fun delete(id: String) {
        file(id).delete()
        prefs.edit().remove("page_$id").remove("marks_$id").apply()
    }
}

object Downloader {

    suspend fun fetch(url: String, dest: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val dir = dest.parentFile ?: throw IOException("مفيش مكان للتخزين")
        dir.mkdirs()
        val part = File(dir, dest.name + ".part")
        if (part.exists()) part.delete()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Qarea/1.0 (Android)")
            }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("السيرفر رجّع $code")
            val total = conn.contentLengthLong
            var done = 0L
            conn.inputStream.use { input ->
                FileOutputStream(part).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 0.99f))
                    }
                    out.flush()
                }
            }
            if (part.length() < 50_000L) throw IOException("الملف ناقص")
            val head = ByteArray(4)
            part.inputStream().use { it.read(head) }
            if (String(head) != "%PDF") throw IOException("الملف مش PDF سليم")
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw IOException("مش قادر يحفظ الملف")
            onProgress(1f)
        } catch (e: Exception) {
            part.delete()
            throw if (e is IOException) e else IOException(e.message ?: "التحميل فشل")
        } finally {
            conn?.disconnect()
        }
    }
}
