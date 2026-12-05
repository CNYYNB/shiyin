package com.louis.myplayer

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.Toast
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat

/** 3.0 网页搜索：在拾音里打开搜索引擎结果。只开 http/https，其它链接交给系统。 */
class WebActivity : ComponentActivity() {
    private lateinit var web: WebView
    private lateinit var titleView: TextView
    private lateinit var bar: ProgressBar
    private lateinit var star: ImageButton
    private var accentColor = 0
    private var fgColor = 0

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val light = (Kv.get(this, "theme") ?: "").contains("light")
        val bg = Color.parseColor(if (light) "#F6F6F8" else "#121214")
        val fg = Color.parseColor(if (light) "#18181B" else "#F1F1F3")
        val accent = Color.parseColor(if (light) "#0FA968" else "#1ED68A")
        accentColor = accent; fgColor = fg
        window.statusBarColor = bg; window.navigationBarColor = bg
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); fitsSystemWindows = true }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4f), 0, dp(4f), 0) }
        fun iconBtn(res: Int, desc: String, onClick: () -> Unit) = ImageButton(this).apply {
            setImageResource(res); setColorFilter(fg)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT) }
            contentDescription = desc
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f))
        }
        top.addView(iconBtn(R.drawable.ic_close, "关闭") { finish() })
        titleView = TextView(this).apply {
            setTextColor(fg); textSize = 15f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(4f) }
        }
        top.addView(titleView)
        star = iconBtn(R.drawable.ic_star_outline, "加书签") { toggleBookmark() }
        top.addView(star)
        top.addView(iconBtn(R.drawable.ic_refresh, "刷新") { web.reload() })
        root.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52f)))

        val frame = FrameLayout(this)
        web = WebView(this).apply { setBackgroundColor(bg) }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progressTintList = android.content.res.ColorStateList.valueOf(accent); visibility = View.GONE
        }
        frame.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        frame.addView(bar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3f)))
        root.addView(frame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = true
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val u = req.url
                if (u.scheme == "http" || u.scheme == "https") {
                    if (WebDownloader.isAudioUrl(u.toString())) { download(u.toString(), null, null); return true }
                    return false
                }
                // 其它协议（应用跳转等）交给系统，打不开就忽略
                try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) {}
                return true
            }
            override fun onPageFinished(view: WebView, url: String?) { titleView.text = view.title ?: url ?: ""; updateStar() }
            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) { updateStar() }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, p: Int) { bar.progress = p; bar.visibility = if (p in 1..99) View.VISIBLE else View.GONE }
            override fun onReceivedTitle(view: WebView, title: String?) { titleView.text = title ?: "" }
        }
        // 网页里的下载：点下载按钮、点直接的音频链接、长按链接，都自己下到手机里
        web.setDownloadListener { dUrl, ua, disp, mime, _ -> download(dUrl, disp, mime) }
        web.setOnLongClickListener {
            val h = web.hitTestResult
            val u = h.extra
            if (u != null && (h.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || h.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) && (u.startsWith("http") || u.startsWith("data:"))) {
                android.app.AlertDialog.Builder(this).setItems(arrayOf("下载这个链接", "复制链接")) { _, w ->
                    if (w == 0) download(u, null, null)
                    else (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("url", u))
                }.show(); true
            } else false
        }
        web.addJavascriptInterface(object {
            @android.webkit.JavascriptInterface fun blob(data: String, name: String) { runOnUiThread { download(data, if (name.isNotEmpty()) "attachment; filename=\"$name\"" else null, null) } }
            @android.webkit.JavascriptInterface fun fail() { runOnUiThread { toast("这个文件没法下载") } }
        }, "SYDL")
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
        })

        val url = intent.getStringExtra(EXTRA_URL) ?: ""
        val scheme = Uri.parse(url).scheme
        if (scheme == "https" || scheme == "http") web.loadUrl(url) else finish()
    }

    // 书签存在 Kv 的 webBookmarks：[{"t":标题,"u":网址}]，搜索页的书签列表读同一份
    private fun loadBm(): org.json.JSONArray = try { org.json.JSONArray(Kv.get(this, "webBookmarks") ?: "[]") } catch (_: Exception) { org.json.JSONArray() }
    private fun bmIndex(arr: org.json.JSONArray, u: String): Int { for (i in 0 until arr.length()) if (arr.optJSONObject(i)?.optString("u") == u) return i; return -1 }
    private fun updateStar() {
        val u = web.url ?: return
        val on = bmIndex(loadBm(), u) >= 0
        star.setImageResource(if (on) R.drawable.ic_star else R.drawable.ic_star_outline)
        star.setColorFilter(if (on) accentColor else fgColor)
        star.contentDescription = if (on) "取消书签" else "加书签"
    }
    private fun toggleBookmark() {
        val u = web.url ?: return
        if (!(u.startsWith("http://") || u.startsWith("https://"))) return
        val arr = loadBm(); val i = bmIndex(arr, u)
        val out = org.json.JSONArray()
        if (i >= 0) {
            for (k in 0 until arr.length()) if (k != i) out.put(arr.get(k))
            toast("已取消书签")
        } else {
            out.put(org.json.JSONObject().put("t", (web.title ?: "").take(80)).put("u", u))
            for (k in 0 until arr.length()) out.put(arr.get(k))
            toast("已加到书签")
        }
        Kv.set(this, "webBookmarks", out.toString())
        updateStar()
    }

    private var toastRef: Toast? = null
    private fun toast(m: String) { toastRef?.cancel(); toastRef = Toast.makeText(this, m, Toast.LENGTH_SHORT).also { it.show() } }

    private fun download(url: String, disp: String?, mime: String?) {
        if (url.startsWith("blob:")) {
            val js = "(function(){fetch('" + url.replace("'", "%27") + "').then(r=>r.blob()).then(b=>{var f=new FileReader();f.onload=function(){SYDL.blob(f.result,'')};f.readAsDataURL(b)}).catch(function(){SYDL.fail()})})()"
            web.evaluateJavascript(js, null); return
        }
        WebDownloader.start(this, url, web.settings.userAgentString, web.url, disp, mime) { msg, p, done ->
            if (isFinishing || isDestroyed) return@start
            if (done) { bar.visibility = View.GONE; toast(msg) }
            else if (p == 0) { toast(msg); bar.progress = 0; bar.visibility = View.VISIBLE }
            else { bar.progress = p; bar.visibility = if (p in 1..99) View.VISIBLE else View.GONE }
        }
    }

    override fun onDestroy() {
        try { (web.parent as? ViewGroup)?.removeView(web); web.destroy() } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object { const val EXTRA_URL = "url" }
}
