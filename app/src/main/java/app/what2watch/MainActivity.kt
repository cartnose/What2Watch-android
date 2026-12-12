package app.what2watch

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var server: ServerSocket? = null
    @Volatile private var snapshot: String = "{}"
    @Volatile private var peerKey: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.setBackgroundColor(0xFF12151F.toInt())
        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        web.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
        web.overScrollMode = android.view.View.OVER_SCROLL_NEVER
        web.isVerticalScrollBarEnabled = false
        web.isHorizontalScrollBarEnabled = false
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.textZoom = 100
        s.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        startPeerServer()
    }

    override fun onDestroy() {
        try { server?.close() } catch (e: Exception) { }
        super.onDestroy()
    }

    // Tiny local web server so devices on the same Wi-Fi can sync directly (no accounts, no internet).
    private fun startPeerServer() {
        thread(isDaemon = true) {
            try {
                val ss = ServerSocket(8765)
                server = ss
                while (!ss.isClosed) {
                    val sock = ss.accept()
                    thread(isDaemon = true) { handlePeer(sock) }
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun handlePeer(sock: Socket) {
        try {
            sock.use { s ->
                s.soTimeout = 8000
                val bin = java.io.BufferedInputStream(s.getInputStream())
                val sb = StringBuilder()
                while (sb.length < 16384) {
                    val c = bin.read()
                    if (c < 0) break
                    sb.append(c.toChar())
                    if (sb.endsWith("\r\n\r\n")) break
                }
                val lines = sb.toString().split("\r\n")
                val first = lines[0].split(" ")
                val method = first.getOrElse(0) { "" }
                val path = first.getOrElse(1) { "" }
                var len = 0
                for (l in lines) if (l.startsWith("Content-Length:", true)) len = l.substringAfter(":").trim().toIntOrNull() ?: 0
                if (len > 8_000_000) len = 0
                var body = ""
                if (len > 0) {
                    val buf = ByteArray(len)
                    var off = 0
                    while (off < len) {
                        val n = bin.read(buf, off, len - off)
                        if (n < 0) break
                        off += n
                    }
                    body = String(buf, 0, off, Charsets.UTF_8)
                }
                val key = path.substringAfter("k=", "").substringBefore("&")
                val out = s.getOutputStream()
                fun send(code: Int, text: String) {
                    val b = text.toByteArray(Charsets.UTF_8)
                    out.write(("HTTP/1.1 $code OK\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n").toByteArray())
                    out.write(b)
                    out.flush()
                }
                if (!path.startsWith("/sync")) { send(404, "{}"); return }
                if (peerKey.isEmpty() || key != peerKey) { send(403, "{\"error\":\"bad key\"}"); return }
                if (method == "POST") {
                    runOnUiThread { web.evaluateJavascript("window.w2wPeerIn(" + JSONObject.quote(body) + ")", null) }
                    send(200, "{\"ok\":true}")
                } else {
                    send(200, snapshot)
                }
            }
        } catch (e: Exception) {
        }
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
            KeyEvent.KEYCODE_MENU -> "Menu"
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY -> "Play"
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_PAGE_DOWN -> "PageDown"
            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_PAGE_UP -> "PageUp"
            else -> null
        }
        if (key != null) {
            if (e.action == KeyEvent.ACTION_DOWN) {
                val rep = e.repeatCount > 0
                if (!rep || key.startsWith("Arrow") || key.startsWith("Page")) {
                    web.evaluateJavascript("window.w2wKey('$key',$rep)", null)
                }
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
        fun publish(json: String) { snapshot = json }

        @JavascriptInterface
        fun setPeerKey(k: String) { peerKey = k }

        @JavascriptInterface
        fun localIp(): String {
            try {
                for (ni in NetworkInterface.getNetworkInterfaces()) {
                    if (!ni.isUp || ni.isLoopback) continue
                    for (a in ni.inetAddresses) {
                        if (a is Inet4Address && !a.isLoopbackAddress && a.isSiteLocalAddress) return a.hostAddress ?: ""
                    }
                }
            } catch (e: Exception) {
            }
            return ""
        }

        @JavascriptInterface
        fun tap(x: Float, y: Float) {
            runOnUiThread {
                web.requestFocus()
                val t = SystemClock.uptimeMillis()
                val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0)
                web.dispatchTouchEvent(down)
                down.recycle()
                val up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, x, y, 0)
                web.dispatchTouchEvent(up)
                up.recycle()
                web.postDelayed({
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.showSoftInput(web, InputMethodManager.SHOW_IMPLICIT)
                }, 300)
            }
        }

        @JavascriptInterface
        fun appInfo(): String {
            return try {
                val pi = packageManager.getPackageInfo(packageName, 0)
                @Suppress("DEPRECATION")
                val code = pi.versionCode
                JSONObject().put("code", code).put("name", pi.versionName ?: "").toString()
            } catch (e: Exception) {
                "{}"
            }
        }

        @JavascriptInterface
        fun download(url: String) {
            thread {
                try {
                    val dir = File(cacheDir, "updates")
                    dir.mkdirs()
                    val f = File(dir, "update.apk")
                    if (f.exists()) f.delete()
                    val c = URL(url).openConnection() as HttpURLConnection
                    c.connectTimeout = 15000
                    c.readTimeout = 30000
                    c.instanceFollowRedirects = true
                    c.setRequestProperty("User-Agent", "What2Watch-updater")
                    val total = c.contentLength
                    c.inputStream.use { input ->
                        f.outputStream().use { out ->
                            val buf = ByteArray(32768)
                            var read = 0L
                            var last = -1
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                read += n
                                if (total > 0) {
                                    val p = (read * 100 / total).toInt()
                                    if (p != last && p % 5 == 0) {
                                        last = p
                                        runOnUiThread { web.evaluateJavascript("window.w2wDl($p,false)", null) }
                                    }
                                }
                            }
                        }
                    }
                    runOnUiThread { web.evaluateJavascript("window.w2wDl(100,true)", null) }
                } catch (e: Exception) {
                    runOnUiThread { web.evaluateJavascript("window.w2wDl(-1,false)", null) }
                }
            }
        }

        @JavascriptInterface
        fun install() {
            runOnUiThread {
                fun report(s: String) = web.evaluateJavascript("window.w2wInstall('$s')", null)
                val f = File(File(cacheDir, "updates"), "update.apk")
                if (!f.exists()) { report("fail"); return@runOnUiThread }
                if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                    try {
                        startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        report("perm")
                    } catch (e: Exception) {
                        report("permfail")
                    }
                    return@runOnUiThread
                }
                try {
                    val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.fileprovider", f)
                    val i = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(i)
                    report("ok")
                } catch (e: Exception) {
                    report("fail")
                }
            }
        }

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
        fun http(id: Int, method: String, url: String, headers: String, body: String, limit: Int) {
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
                    if (limit > 0 && st != null) {
                        val r = st.bufferedReader(Charsets.UTF_8)
                        val buf = CharArray(limit)
                        var n = 0
                        while (n < limit) {
                            val k = r.read(buf, n, limit - n)
                            if (k < 0) break
                            n += k
                        }
                        text = String(buf, 0, n)
                        c.disconnect()
                    } else {
                        text = st?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                    }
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
