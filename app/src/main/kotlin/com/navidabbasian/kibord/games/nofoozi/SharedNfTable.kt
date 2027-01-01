package com.navidabbasian.kibord.games.nofoozi

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import com.navidabbasian.kibord.core.ui.theme.LocalKiStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.navidabbasian.kibord.R
import com.navidabbasian.kibord.online.Endpoints
import org.json.JSONObject

// All executable content is packaged. Only signaling and the optional relay use the server.
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SharedNfTable(name: String, rounds: Int, leave: () -> Unit) {
    val style = LocalKiStyle.current.key
    val page = remember { mutableStateOf<WebView?>(null) }
    BackHandler {
        val web = page.value
        if (web == null) leave() else web.evaluateJavascript("window.exitTable?.()") {
            if (it != "true") leave()
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding(),
        factory = { context ->
            WebView(context).apply {
                page.value = this
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptEnabled = true
                keepScreenOn = true
                val base = Endpoints.api + "/nf/"
                webViewClient = object : WebViewClient() {
                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun shouldOverrideUrlLoading(view: WebView, url: String) = true
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val url = request.url.toString()
                        fun asset(file: String, mime: String) =
                            WebResourceResponse(mime, "UTF-8", context.assets.open(file))
                        return when (url) {
                            base + "table.html" -> {
                                val html = context.assets.open("nf/table.html").bufferedReader().use { it.readText() }
                                    .replace("__STYLE__", style)
                                    .replace("__ROUNDS__", rounds.coerceIn(1, 10).toString())
                                    .replace("__NAME__", JSONObject.quote(name.take(20)).replace("<", "\\u003c"))
                                WebResourceResponse("text/html", "UTF-8", html.byteInputStream())
                            }
                            base + "lan.js" -> asset("nf/lan.js", "text/javascript")
                            base + "studio.js" -> asset("nf/studio.js", "text/javascript")
                            base + "words.json" -> asset("nofoozi.json", "application/json")
                            base + "font.ttf" -> {
                                // Stream the existing binary TTF, avoiding a second packaged font.
                                @SuppressLint("ResourceType")
                                val font = context.resources.openRawResource(R.font.vazirmatn_regular)
                                WebResourceResponse("font/ttf", null, font)
                            }
                            Endpoints.api + "/api/v1/web/lan-invite" -> if (request.method == "POST") null else blocked()
                            else -> blocked()
                        }
                    }

                    private fun blocked() = WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), null)
                }
                loadUrl(base + "table.html")
            }
        },
        onRelease = { page.value = null; it.destroy() },
        update = { web ->
            web.webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView, title: String?) {
                    if (title == "nf-closed") leave()
                }
            }
        },
    )
}
