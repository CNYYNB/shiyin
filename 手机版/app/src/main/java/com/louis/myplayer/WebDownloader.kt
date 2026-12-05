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
                var name = clean(URLUtil.guessFileName(cur.toString(), conn.getHeaderField("Content-Disposition") ?: disp, m))
                if (name.endsWith(".bin")) {
                    for (u in listOf(cur.toString(), url)) {
                        val seg = Uri.parse(u).lastPathSegment ?: continue
                        val e = seg.substringAfterLast('.', "").lowercase()
                        if (e in AUDIO_EXT) { name = clean(seg); break }
                    }
                }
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

    /** 看文件开头几个字节认格式，返回 扩展名 to MIME */
    private fun sniff(b: ByteArray, n: Int): Pair<String, String>? {
        fun at(i: Int, s: String) = n >= i + s.length && String(b, i, s.length, Charsets.ISO_8859_1) == s
        return when {
            at(0, "ID3") -> "mp3" to "audio/mpeg"
            n >= 2 && (b[0].toInt() and 0xFF) == 0xFF && (b[1].toInt() and 0xE0) == 0xE0 && (b[1].toInt() and 0x06) != 0 -> "mp3" to "audio/mpeg"
            n >= 2 && (b[0].toInt() and 0xFF) == 0xFF && (b[1].toInt() and 0xF6) == 0xF0 -> "aac" to "audio/aac"
            at(0, "fLaC") -> "flac" to "audio/flac"
            at(0, "OggS") -> (if (n >= 36 && String(b, 28, 8, Charsets.ISO_8859_1) == "OpusHead") "opus" else "ogg") to "audio/ogg"
            at(0, "RIFF") && at(8, "WAVE") -> "wav" to "audio/wav"
            at(4, "ftyp") -> "m4a" to "audio/mp4"
            at(0, "MAC ") -> "ape" to "audio/x-ape"
            at(0, "FORM") && at(8, "AIFF") -> "aiff" to "audio/aiff"
            n >= 4 && (b[0].toInt() and 0xFF) == 0x30 && (b[1].toInt() and 0xFF) == 0x26 && (b[2].toInt() and 0xFF) == 0xB2 && (b[3].toInt() and 0xFF) == 0x75 -> "wma" to "audio/x-ms-wma"
            at(0, "DSD ") -> "dsf" to "audio/x-dsf"
            else -> null
        }
    }

    private fun save(app: Context, name0: String, mime0: String, total: Long, input0: InputStream, status: (String, Int, Boolean) -> Unit) {
        val input = java.io.BufferedInputStream(input0, 64 * 1024)
        input.mark(64); val head = ByteArray(40); var hn = 0
        while (hn < head.size) { val r = input.read(head, hn, head.size - hn); if (r < 0) break; hn += r }
        input.reset()
        var rawName = name0; var mime = mime0
        val curExt = rawName.substringAfterLast('.', "").lowercase()
        val known = curExt in AUDIO_EXT
        sniff(head, hn)?.let { (e, m) ->
            if (!known || curExt == "bin") { rawName = (if (rawName.contains('.')) rawName.substringBeforeLast('.') else rawName) + "." + e }
            mime = m
        }
        if (mime == "application/octet-stream" || mime.isEmpty()) {
            val e = rawName.substringAfterLast('.', "").lowercase()
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(e)?.let { mime = it }
        }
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
        post(status, if (audio) "下好了，在 音乐/拾音，回到拾音就能看到" else if (ext == "bin") "下好了，但这不是能播的音频，在 下载/拾音" else "下好了，在 下载/拾音", 100, true)
    }
}
