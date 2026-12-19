package com.haleo.myapp

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.haleo.myapp.bridge.HaleoBridge
import org.json.JSONObject
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var entryUrl = "file:///android_asset/www/index.html"
    private var openExternalInBrowser = false
    private var antiCopyEnabled = true
    private var offlineCacheEnabled = true
    private var adblockEnabled = true
    private val blockedHosts = HashSet<String>()
    private var bridgeJs: String = ""

    private fun loadRuntimeConfig() {
        try {
            val raw = assets.open("config.json").bufferedReader().use { it.readText() }
            val cfg = JSONObject(raw)
            entryUrl = cfg.optString("entry", entryUrl)
            cfg.optJSONObject("ui")?.let { ui ->
                openExternalInBrowser = ui.optString("externalLinks", "in_app") == "browser"
                val barCol = ui.optString("statusBarColor", "#0f0f1a")
                runCatching { window.statusBarColor = Color.parseColor(barCol) }
            }
            cfg.optJSONObject("security")?.let { sec ->
                antiCopyEnabled = sec.optBoolean("antiCopy", antiCopyEnabled)
                if (sec.optBoolean("flagSecure", false)) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            cfg.optJSONObject("features")?.let { feat ->
                offlineCacheEnabled = feat.optBoolean("offlineCache", offlineCacheEnabled)
                adblockEnabled = feat.optBoolean("adblockEnabled", adblockEnabled)
            }
        } catch (_: Exception) {
            // Fallback to compiled defaults when config.json is absent
        }

        if (adblockEnabled) {
            runCatching {
                assets.open("adblock_hosts.txt").bufferedReader().useLines { lines ->
                    lines.map { it.trim().lowercase() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .forEach { blockedHosts.add(it) }
                }
            }
        }
        runCatching {
            bridgeJs = assets.open("native-bridge.js").bufferedReader().use { it.readText() }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        loadRuntimeConfig()

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            cacheMode = if (offlineCacheEnabled) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        webView.addJavascriptInterface(HaleoBridge(this, webView), "HaleoSDK")
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): WebResourceResponse? {
                if (adblockEnabled && blockedHosts.isNotEmpty()) {
                    val host = req.url.host?.lowercase() ?: ""
                    if (blockedHosts.any { host == it || host.endsWith(".$it") }) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                return super.shouldInterceptRequest(view, req)
            }

            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val url = req.url.toString()
                return if (openExternalInBrowser && url.startsWith("http")) {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    true
                } else false
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                if (bridgeJs.isNotEmpty()) {
                    view.evaluateJavascript(bridgeJs, null)
                }
                if (antiCopyEnabled) {
                    view.evaluateJavascript(
                        "document.body.style.userSelect='none';document.addEventListener('contextmenu',e=>e.preventDefault());",
                        null
                    )
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        webView.loadUrl(entryUrl)
    }
}