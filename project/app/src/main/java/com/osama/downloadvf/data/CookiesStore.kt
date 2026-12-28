package com.osama.downloadvf.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException

/** Keeps imported browser cookies in app-private, non-backed-up storage only. */
object CookiesStore {
    private const val FILE_NAME = "youtube-cookies.txt"
    private const val MAX_BYTES = 10L * 1024L * 1024L

    fun getFile(context: Context): File? =
        File(context.noBackupFilesDir, FILE_NAME).takeIf { it.isFile && it.length() > 0L }

    @Synchronized
    @Throws(IOException::class)
    fun import(context: Context, uri: Uri): File {
        val temporary = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
        val destination = File(context.noBackupFilesDir, FILE_NAME)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("تعذر فتح ملف Cookies.")
            input.use { source ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_BYTES) throw IOException("ملف Cookies أكبر من الحد المسموح (10 MB).")
                        output.write(buffer, 0, count)
                    }
                }
            }
            val header = temporary.inputStream().bufferedReader().use { it.readLine().orEmpty() }
            if (!header.contains("Netscape", ignoreCase = true) &&
                !header.contains("HTTP Cookie", ignoreCase = true) &&
                !header.startsWith("#"))
                throw IOException("الملف ليس بصيغة Netscape cookies.txt.")
            if (destination.exists() && !destination.delete()) throw IOException("تعذر استبدال ملف Cookies السابق.")
            if (!temporary.renameTo(destination)) throw IOException("تعذر حفظ ملف Cookies داخل التطبيق.")
            return destination
        } catch (error: Exception) {
            temporary.delete()
            if (error is IOException) throw error
            throw IOException("فشل استيراد ملف Cookies.", error)
        }
    }

    @Synchronized
    fun clear(context: Context): Boolean {
        val file = File(context.noBackupFilesDir, FILE_NAME)
        return !file.exists() || file.delete()
    }
}
