package com.rovian.workspace

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Rovian Workspace: the web app at [HOME], full screen, as an app.
 *
 * What makes it an app rather than a browser tab: it opens straight into Workspace with its logo while the page loads;
 * uploads open Android's file picker; exports save to Downloads (including files the editors make in the page);
 * camera and microphone are asked for only when a page needs them; Back steps back through Workspace; links to
 * other sites open in a browser tab; and with no connection it says so and offers Try again.
 */
class MainActivity : ComponentActivity() {
    companion object {
        const val HOST = "rovianwork.base44.app"
        const val HOME = "https://$HOST/"
        /** The oldest web engine that runs Workspace's code (the JavaScript Chrome 87 runs; older engines stop at a syntax error and show only the bare page). */
        const val MIN_WEBVIEW = 87
    }

    private lateinit var web: WebView
    private lateinit var splash: View
    private lateinit var offline: View
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingPermission: PermissionRequest? = null
    private var loadedOnce = false

    private val pickFiles = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uris = if (r.resultCode == Activity.RESULT_OK) WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data)
            ?: r.data?.clipData?.let { c -> Array(c.itemCount) { c.getItemAt(it).uri } } else null
        fileCallback?.onReceiveValue(uris); fileCallback = null
    }

    private val askMedia = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        val req = pendingPermission ?: return@registerForActivityResult
        val allowed = req.resources.filter { res ->
            when (res) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> granted[Manifest.permission.CAMERA] == true || has(Manifest.permission.CAMERA)
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> granted[Manifest.permission.RECORD_AUDIO] == true || has(Manifest.permission.RECORD_AUDIO)
                else -> false
            }
        }.toTypedArray()
        if (allowed.isEmpty()) req.deny() else req.grant(allowed)
        pendingPermission = null
    }

    private val askStorage = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) toast("Rovian Workspace needs storage access to save to Downloads on this version of Android.")
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.setSupportZoom(false)
            settings.userAgentString = settings.userAgentString + " RovianWorkspaceAndroid/" + BuildConfigLite.version(this@MainActivity)
            setBackgroundColor(Color.parseColor("#F9FAFB"))
            overScrollMode = View.OVER_SCROLL_NEVER
            webViewClient = Client()
            webChromeClient = Chrome()
            addJavascriptInterface(SaveBridge(this@MainActivity), "RovianSave")
            setDownloadListener { url, ua, cd, mime, _ -> download(url, ua, cd, mime) }
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        splash = buildSplash()
        offline = buildOffline()
        setContentView(FrameLayout(this).apply {
            addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(offline, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(splash, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        })
        offline.visibility = View.GONE

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else { isEnabled = false; onBackPressedDispatcher.onBackPressed() } }
        })

        // Workspace is a modern web app. Android 8 phones that never updated "Android System WebView" carry an engine
        // too old to run it (it shows a blank page), so say so and offer the update instead of a white screen.
        val engine = WebView.getCurrentWebViewPackage()
        val major = engine?.versionName?.substringBefore('.')?.toIntOrNull()
        if (engine != null && major != null && major < MIN_WEBVIEW) {
            (splash.parent as FrameLayout).addView(buildUpdate(engine.packageName, engine.versionName),
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            splash.visibility = View.GONE
            return
        }
        start(savedInstanceState)
    }

    private fun start(savedInstanceState: Bundle?) {
        if (savedInstanceState != null) web.restoreState(savedInstanceState) else web.loadUrl(startUrl(intent))
        // Never leave the logo up for long: after 8 seconds show whatever has loaded.
        splash.postDelayed({ hideSplash() }, 8000)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { if (it.host == HOST) web.loadUrl(it.toString()) }
    }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); web.saveState(outState) }
    override fun onPause() { super.onPause(); web.onPause(); CookieManager.getInstance().flush() }
    override fun onResume() { super.onResume(); web.onResume() }

    private fun startUrl(i: Intent?): String = i?.data?.takeIf { it.host == HOST }?.toString() ?: HOME

    // ---------------------------------------------------------------- the page

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            return when {
                uri.scheme == "https" && (uri.host == HOST || uri.host?.endsWith(".base44.app") == true || uri.host == "base44.app") -> false
                // Google refuses to sign in inside apps' web views: sign in in the browser, which comes back here by link.
                uri.host?.contains("accounts.google.") == true -> { openOutside(uri); true }
                uri.scheme == "mailto" || uri.scheme == "tel" || uri.scheme == "intent" -> { runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }; true }
                uri.scheme == "http" || uri.scheme == "https" -> { openOutside(uri); true }
                else -> true
            }
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { offline.visibility = View.GONE }

        override fun onPageFinished(view: WebView, url: String?) {
            loadedOnce = true
            hideSplash()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) { offline.visibility = View.VISIBLE; hideSplash() }
        }
    }

    private inner class Chrome : WebChromeClient() {
        private var full: View? = null

        override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
            fileCallback?.onReceiveValue(null)
            fileCallback = callback
            val pick = runCatching { params.createIntent() }.getOrNull() ?: Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
            if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            return try { pickFiles.launch(Intent.createChooser(pick, "Choose files")); true } catch (_: Exception) { fileCallback = null; false }
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            runOnUiThread {
                val need = request.resources.mapNotNull {
                    when (it) {
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                        else -> null
                    }
                }
                if (need.isEmpty()) { request.deny(); return@runOnUiThread }
                pendingPermission = request
                askMedia.launch(need.toTypedArray())
            }
        }

        override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
            full = view
            (window.decorView as FrameLayout).addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }

        override fun onHideCustomView() { full?.let { (window.decorView as FrameLayout).removeView(it) }; full = null }
    }

    // ---------------------------------------------------------------- saving files

    private fun download(url: String, ua: String?, contentDisposition: String?, mime: String?) {
        val name = URLUtil.guessFileName(url, contentDisposition, mime)
        when {
            // Files the editors make inside the page (blob: and data: links): the page hands the bytes over.
            url.startsWith("blob:") -> web.evaluateJavascript(
                "(function(){fetch('$url').then(r=>r.blob()).then(b=>{var f=new FileReader();f.onloadend=function(){RovianSave.save(f.result," +
                    "${jsString(name)}, b.type||${jsString(mime ?: "application/octet-stream")})};f.readAsDataURL(b);});})()", null)
            url.startsWith("data:") -> SaveBridge(this).save(url, name, mime ?: "application/octet-stream")
            else -> {
                if (Build.VERSION.SDK_INT < 29 && !has(Manifest.permission.WRITE_EXTERNAL_STORAGE)) { askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE); return }
                val req = DownloadManager.Request(Uri.parse(url)).setMimeType(mime).addRequestHeader("User-Agent", ua)
                    .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                runCatching { getSystemService(DownloadManager::class.java).enqueue(req); toast("Saving $name to Downloads") }
                    .onFailure { toast("Couldn't save $name.") }
            }
        }
    }

    private fun jsString(s: String) = "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'"

    // ---------------------------------------------------------------- the logo while it loads, and offline

    private fun buildSplash(): View = FrameLayout(this).apply {
        setBackgroundColor(Color.parseColor("#F9FAFB"))
        isClickable = true
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(ImageView(context).apply { setImageResource(R.drawable.workspace_logo); adjustViewBounds = true },
                LinearLayout.LayoutParams(dp(112), dp(112)))
            addView(TextView(context).apply {
                text = "Rovian Workspace"; setTextColor(Color.parseColor("#121419")); textSize = 22f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, dp(18), 0, dp(22))
            })
            addView(ProgressBar(context, null, android.R.attr.progressBarStyleSmall).apply { isIndeterminate = true }, LinearLayout.LayoutParams(dp(22), dp(22)))
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun hideSplash() {
        if (splash.visibility != View.VISIBLE || splash.alpha < 1f) return
        splash.animate().alpha(0f).setDuration(320).setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f))
            .withEndAction { splash.visibility = View.GONE }.start()
    }

    private fun buildOffline(): View = FrameLayout(this).apply {
        setBackgroundColor(Color.parseColor("#F9FAFB"))
        isClickable = true
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(32), 0, dp(32), 0)
            addView(TextView(context).apply { text = "You're offline"; setTextColor(Color.parseColor("#121419")); textSize = 22f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) })
            addView(TextView(context).apply {
                text = "Rovian Workspace needs a connection. Your work is saved online, so nothing is lost."
                setTextColor(Color.parseColor("#5B6170")); textSize = 15f; gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(22))
            })
            addView(Button(context).apply {
                text = "Try again"; isAllCaps = false
                setOnClickListener { offline.visibility = View.GONE; if (loadedOnce) web.reload() else web.loadUrl(HOME) }
            })
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun buildUpdate(pkg: String, version: String?): View = FrameLayout(this).apply {
        setBackgroundColor(Color.parseColor("#F9FAFB"))
        isClickable = true
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(32), 0, dp(32), 0)
            addView(ImageView(context).apply { setImageResource(R.drawable.workspace_logo); adjustViewBounds = true }, LinearLayout.LayoutParams(dp(72), dp(72)))
            addView(TextView(context).apply {
                text = "Update Android System WebView"; setTextColor(Color.parseColor("#121419")); textSize = 22f; gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setPadding(0, dp(18), 0, 0)
            })
            addView(TextView(context).apply {
                text = "Rovian Workspace runs on the phone's web engine, and this one (version ${version ?: "unknown"}) is too old for it. " +
                    "Updating it is free and also makes other apps safer."
                setTextColor(Color.parseColor("#5B6170")); textSize = 15f; gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(22))
            })
            addView(Button(context).apply {
                text = "Update WebView"; isAllCaps = false
                setOnClickListener {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))) }
                        .onFailure { openOutside(Uri.parse("https://play.google.com/store/apps/details?id=$pkg")) }
                }
            })
            addView(Button(context, null, android.R.attr.borderlessButtonStyle).apply {
                text = "Try anyway"; isAllCaps = false
                setOnClickListener { (this@apply.parent.parent as View).visibility = View.GONE; splash.visibility = View.VISIBLE; start(null) }
            })
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun openOutside(uri: Uri) {
        runCatching { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this, uri) }
            .onFailure { runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) } }
    }

    private fun has(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}

/** Receives files the page made (as data: URLs) and saves them to Downloads. */
class SaveBridge(private val ctx: Context) {
    @JavascriptInterface
    fun save(dataUrl: String, name: String, mime: String) {
        val bytes = runCatching { Base64.decode(dataUrl.substringAfter(","), Base64.DEFAULT) }.getOrNull() ?: return
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: error("no uri")
                ctx.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
            } else {
                @Suppress("DEPRECATION") val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
                File(dir, name).writeBytes(bytes)
            }
        }.isSuccess
        (ctx as? Activity)?.runOnUiThread {
            Toast.makeText(ctx, if (ok) "Saved $name to Downloads" else "Couldn't save $name. On Android 8 and 9, allow storage for Rovian Workspace in Settings.", Toast.LENGTH_LONG).show()
        }
    }
}

/** The app's version name, for the user agent (so Workspace can tell it's running in the app). */
object BuildConfigLite {
    fun version(ctx: Context): String = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0.1"
}
