package com.louis.myplayer

import android.content.Context
import org.json.JSONObject

/** The play mode the user picked in 拾音 (all = 顺序播放, one = 单曲循环, shuffle = 随机). Saved on its own so it survives everything. */
object PlayMode {
    private const val KEY = "playMode"
    private val OK = setOf("all", "one", "shuffle")

    fun get(ctx: Context): String {
        Kv.get(ctx, KEY)?.trim()?.let { if (it in OK) return it }
        // 升级前只存在会话里
        val legacy = try { JSONObject(Kv.get(ctx, "session") ?: "").optString("mode") } catch (_: Exception) { "" }
        return if (legacy in OK) legacy else "all"
    }

    fun set(ctx: Context, mode: String) { if (mode in OK) Kv.set(ctx, KEY, mode) }
}
