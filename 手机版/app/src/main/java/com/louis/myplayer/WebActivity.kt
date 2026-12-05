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
import android.app.DownloadManager
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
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

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val light = (Kv.get(this, "theme") ?: "").contains("light")
        val bg = Color.parseColor(if (light) "#F6F6F8" else "#121214")
        val fg = Color.parseColor(if (light) "#18181B" else "#F1F1F3")
        val accent = Color.parseColor(if (light) "#0FA968" else "#1ED68A")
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
                if (u.scheme == "http" || u.scheme == "https") return false
                // 其它协议（应用跳转等）交给系统，打不开就忽略
                try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) {}
                return true
            }
            override fun onPageFinished(view: WebView, url: String?) { titleView.text = view.title ?: url ?: "" }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, p: Int) { bar.progress = p; bar.visibility = if (p in 1..99) View.VISIBLE else View.GONE }
            override fun onReceivedTitle(view: WebView, title: String?) { titleView.text = title ?: "" }
        }
        // 网页里的下载：交给系统下载管理器，存到 音乐/拾音，下完系统媒体库会收录，回到拾音自动扫进曲库
        web.setDownloadListener { dUrl, ua, disp, mime, _ ->
            val sc = Uri.parse(dUrl).scheme
            if (sc != "http" && sc != "https") { Toast.makeText(this, "这个文件没法下载", Toast.LENGTH_SHORT).show(); return@setDownloadListener }
            try {
                val name = URLUtil.guessFileName(dUrl, disp, mime).replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val req = DownloadManager.Request(Uri.parse(dUrl)).apply {
                    setMimeType(mime)
                    CookieManager.getInstance().getCookie(dUrl)?.let { addRequestHeader("Cookie", it) }
                    addRequestHeader("User-Agent", ua)
                    setTitle(name)
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "拾音/" + name)
                    @Suppress("DEPRECATION") allowScanningByMediaScanner()
                }
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                Toast.makeText(this, "开始下载：$name", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "下载失败", Toast.LENGTH_SHORT).show()
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
        })

        val url = intent.getStringExtra(EXTRA_URL) ?: ""
        val scheme = Uri.parse(url).scheme
        if (scheme == "https" || scheme == "http") web.loadUrl(url) else finish()
    }

    override fun onDestroy() {
        try { (web.parent as? ViewGroup)?.removeView(web); web.destroy() } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object { const val EXTRA_URL = "url" }
}
