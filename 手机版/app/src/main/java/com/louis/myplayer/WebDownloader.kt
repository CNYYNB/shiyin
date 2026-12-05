package com.louis.myplayer

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/** 网页下载：自己下（带 Cookie、UA、Referer），音频存 音乐/拾音，其它存 下载/拾音。 */
object WebDownloader {
    private val AUDIO_EXT = setOf("mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "ape", "wma", "alac", "aiff", "dsf", "lrc")
    private val main = Handler(Looper.getMainLooper())

    fun isAudioUrl(u: String): Boolean {
        val path = Uri.parse(u).path?.lowercase() ?: return false
        return AUDIO_EXT.any { path.endsWith(".$it") }
    }

    private fun clean(n: String) = n.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").trim().ifEmpty { "download" }

    /** status(msg, progress 0..100 or -1, done) */
    fun start(ctx: Context, url: String, ua: String?, referer: String?, disp: String?, mime: String?, status: (String, Int, Boolean) -> Unit) {
        val app = ctx.applicationContext
        Thread {
            try {
                if (url.startsWith("data:")) {
                    val comma = url.indexOf(','); val head = url.substring(5, comma)
                    val m = head.substringBefore(';').ifEmpty { "application/octet-stream" }
                    val bytes = if (head.contains("base64")) Base64.decode(url.substring(comma + 1), Base64.DEFAULT) else Uri.decode(url.substring(comma + 1)).toByteArray()
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(m) ?: "bin"
                    save(app, "download.$ext", m, bytes.size.toLong(), bytes.inputStream(), status)
                    return@Thread
                }
                var conn: HttpURLConnection
                var cur = URL(url); var hops = 0
                while (true) {
                    conn = (cur.openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false; connectTimeout = 15000; readTimeout = 30000
                        ua?.let { setRequestProperty("User-Agent", it) }
                        referer?.let { setRequestProperty("Referer", it) }
                        CookieManager.getInstance().getCookie(cur.toString())?.let { setRequestProperty("Cookie", it) }
                    }
                    val code = conn.responseCode
                    if (code in 300..399 && hops < 8) {
                        val loc = conn.getHeaderField("Location") ?: break
                        cur = URL(cur, loc); hops++; conn.disconnect(); continue
                    }
                    if (code !in 200..299) { post(status, "下载失败（网站返回 $code）", -1, true); conn.disconnect(); return@Thread }
                    break
                }
                if (cur.protocol != "https" && cur.protocol != "http") { post(status, "这个文件没法下载", -1, true); return@Thread }
                val m = (conn.contentType ?: mime ?: "").substringBefore(';').trim().ifEmpty { "application/octet-stream" }
                if (m.startsWith("text/html")) { post(status, "这是网页，不是文件，没法下载", -1, true); conn.disconnect(); return@Thread }
                val name = clean(URLUtil.guessFileName(cur.toString(), conn.getHeaderField("Content-Disposition") ?: disp, m))
                save(app, name, m, conn.contentLengthLong, conn.inputStream, status)
                conn.disconnect()
            } catch (e: Exception) {
                post(status, "下载失败：" + (e.message ?: e.javaClass.simpleName).take(60), -1, true)
            }
        }.start()
    }

    private fun post(s: (String, Int, Boolean) -> Unit, msg: String, p: Int, done: Boolean) = main.post { s(msg, p, done) }

    private fun copy(input: InputStream, out: OutputStream, total: Long, status: (String, Int, Boolean) -> Unit, name: String) {
        val buf = ByteArray(64 * 1024); var got = 0L; var last = -1
        input.use { i -> out.use { o ->
            while (true) {
                val n = i.read(buf); if (n < 0) break
                o.write(buf, 0, n); got += n
                if (total > 0) { val p = (got * 100 / total).toInt(); if (p != last) { last = p; post(status, name, p, false) } }
            }
        } }
    }

    private fun save(app: Context, rawName: String, mime: String, total: Long, input: InputStream, status: (String, Int, Boolean) -> Unit) {
        val ext = rawName.substringAfterLast('.', "").lowercase()
        val audio = mime.startsWith("audio/") || ext in AUDIO_EXT
        post(status, "开始下载：$rawName", 0, false)
        if (Build.VERSION.SDK_INT >= 29) {
            val coll = if (audio) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                       else MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, rawName)
                if (mime != "application/octet-stream") put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, if (audio) "Music/拾音" else "Download/拾音")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = app.contentResolver.insert(coll, cv) ?: throw IllegalStateException("没法建文件")
            try {
                copy(input, app.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("没法写文件"), total, status, rawName)
                app.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) { try { app.contentResolver.delete(uri, null, null) } catch (_: Exception) {}; throw e }
        } else {
            val dir = if (audio) File(Environment.getExternalStorageDirectory(), "Music/拾音") else File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "拾音")
            dir.mkdirs()
            var f = File(dir, rawName); var i = 1
            while (f.exists()) { f = File(dir, rawName.substringBeforeLast('.') + "($i)." + ext); i++ }
            copy(input, f.outputStream(), total, status, rawName)
            MediaScannerConnection.scanFile(app, arrayOf(f.absolutePath), null, null)
        }
        post(status, if (audio) "下好了，在 音乐/拾音，回到拾音就能看到" else "下好了，在 下载/拾音", 100, true)
    }
}
