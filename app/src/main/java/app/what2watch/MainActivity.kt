package app.what2watch

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.setBackgroundColor(0xFF12151F.toInt())
        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    override fun onPause() {
        web.onPause()
        super.onPause()
    }

    // Remote control: send D-pad / OK / Back straight to the page so navigation behaves the same on every device.
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val key = when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> "ArrowUp"
            KeyEvent.KEYCODE_DPAD_DOWN -> "ArrowDown"
            KeyEvent.KEYCODE_DPAD_LEFT -> "ArrowLeft"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "ArrowRight"
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "Enter"
            else -> null
        }
        if (key != null) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                web.evaluateJavascript("window.w2wKey('$key')", null)
            }
            return true
        }
        if (e.keyCode == KeyEvent.KEYCODE_BACK) {
            if (e.action == KeyEvent.ACTION_UP) {
                web.evaluateJavascript("window.w2wBack()") { r ->
                    if (r != "true") finish()
                }
            }
            return true
        }
        return super.dispatchKeyEvent(e)
    }

    inner class Bridge {
        @JavascriptInterface
        fun isTv(): Boolean =
            packageManager.hasSystemFeature("android.software.leanback") ||
                packageManager.hasSystemFeature("amazon.hardware.fire_tv")

        @JavascriptInterface
        fun keyboard() {
            runOnUiThread {
                web.requestFocus()
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(web, InputMethodManager.SHOW_IMPLICIT)
            }
        }

        @JavascriptInterface
        fun share(text: String) {
            runOnUiThread {
                val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                startActivity(Intent.createChooser(i, "Share room code"))
            }
        }

        @JavascriptInterface
        fun copy(text: String) {
            runOnUiThread {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("code", text))
            }
        }

        @JavascriptInterface
        fun launch(url: String, pkgs: String, force: String) {
            runOnUiThread {
                var ok = false
                fun tryStart(i: Intent?): Boolean {
                    if (i == null) return false
                    return try {
                        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        true
                    } catch (e: Exception) {
                        false
                    }
                }
                fun appIntent(name: String): Intent? =
                    packageManager.getLaunchIntentForPackage(name)
                        ?: packageManager.getLeanbackLaunchIntentForPackage(name)
                if (force.isNotEmpty()) {
                    if (url.isNotEmpty()) ok = tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(force))
                    if (!ok) ok = tryStart(appIntent(force))
                }
                if (!ok && url.isNotEmpty()) ok = tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                if (!ok) {
                    for (p in pkgs.split(",")) {
                        val name = p.trim()
                        if (name.isEmpty()) continue
                        if (tryStart(appIntent(name))) {
                            ok = true
                            break
                        }
                    }
                }
                if (!ok) web.evaluateJavascript("window.w2wLaunchFailed&&window.w2wLaunchFailed()", null)
            }
        }

        @JavascriptInterface
        fun http(id: Int, method: String, url: String, headers: String, body: String) {
            thread {
                var status = 0
                var text = ""
                var loc = ""
                try {
                    val c = URL(url).openConnection() as HttpURLConnection
                    c.requestMethod = method
                    c.connectTimeout = 15000
                    c.readTimeout = 15000
                    c.instanceFollowRedirects = true
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11; AFTMM Build/RS) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    c.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    if (headers.isNotEmpty()) {
                        val h = JSONObject(headers)
                        for (k in h.keys()) c.setRequestProperty(k, h.getString(k))
                    }
                    if (body.isNotEmpty()) {
                        c.doOutput = true
                        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    }
                    status = c.responseCode
                    loc = c.getHeaderField("Location") ?: ""
                    val st = if (status >= 400) c.errorStream else c.inputStream
                    text = st?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                } catch (e: Exception) {
                    status = 0
                    text = e.toString()
                }
                val js = "window.w2wHttp($id,$status,${JSONObject.quote(loc)},${JSONObject.quote(text)})"
                runOnUiThread { web.evaluateJavascript(js, null) }
            }
        }
    }
}
