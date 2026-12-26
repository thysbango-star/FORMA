package com.rovian.forma

import android.app.Activity
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import com.rovian.forma.state.FormaStore
import com.rovian.forma.ui.FormaApp
import com.rovian.forma.ui.FormaUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Process-wide state, so Rovian survives Activity recreation (rotation, theme changes). */
class FormaApplication : Application() {
    lateinit var platform: AndroidPlatform
    lateinit var store: FormaStore
    /** What's open over Home; lives here so rotation and theme changes keep it. */
    val ui = FormaUi()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        HyperOhAndroid.start(this)   // before the platform and store: icon sizes and motion follow the tier
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            // Remember the crash (HyperOH's safe mode counts them).
            try { getSharedPreferences("forma-crash", MODE_PRIVATE).edit().putLong("crashedAt", System.currentTimeMillis()).commit() } catch (_: Throwable) {}
            HyperOhAndroid.noteCrash(this)
            previous?.uncaughtException(t, e)
        }
        platform = AndroidPlatform(this)
        store = FormaStore(platform, scope) { System.currentTimeMillis() }
    }
}

/**
 * Forma's Home activity: the new UI (Home, the App library with Rovian's installer, the Control Centre), drawn
 * over the phone's own wallpaper, on the glass and colour engines.
 */
class MainActivity : ComponentActivity(), ActivityHost {
    private val app get() = application as FormaApplication

    private var onImage: ((Uri?) -> Unit)? = null
    private var onVoice: ((String) -> Unit)? = null
    private var onPermission: ((Boolean) -> Unit)? = null
    private var onWidget: ((Boolean) -> Unit)? = null
    private var pendingWidgetId = -1

    private val imagePicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> onImage?.invoke(uri); onImage = null }
    private val voiceLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode == Activity.RESULT_OK && text != null) onVoice?.invoke(text)
        onVoice = null
    }
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> onPermission?.invoke(ok); onPermission = null; app.platform.onResume() }
    private val roleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { app.platform.onResume() }
    private val widgetPick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(pendingWidgetId)
            if (info?.configure != null) {
                try {
                    widgetConfigure.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(info.configure)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId))
                    return@registerForActivityResult
                } catch (_: Throwable) {}
            }
            onWidget?.invoke(true)
        } else onWidget?.invoke(false)
        onWidget = null
    }
    private val widgetConfigure = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        onWidget?.invoke(r.resultCode == Activity.RESULT_OK); onWidget = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        app.platform.host = this
        getSharedPreferences("forma-crash", MODE_PRIVATE).edit().remove("crashedAt").apply()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            // As Home there is nowhere to go back to; opened as an app, Back leaves.
            override fun handleOnBackPressed() {
                if (app.ui.back()) return
                if (!isDefaultHome()) { isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true }
            }
        })
        setContent { FormaApp(app.store, app.ui) }
    }

    /** The Home button while Forma is already showing: close whatever is open, as a Home screen should. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) app.ui.home()
    }

    private fun isDefaultHome() = app.platform.isDefaultHome() == true

    override fun onStart() { super.onStart(); app.platform.setVisible(true); try { app.platform.widgetHost.startListening() } catch (_: Throwable) {} }
    override fun onStop() { super.onStop(); app.platform.setVisible(false); try { app.platform.widgetHost.stopListening() } catch (_: Throwable) {} }
    override fun onResume() {
        super.onResume()
        HyperOhAndroid.attach(this)
        // HyperOH: on weaker phones, the refresh that follows a return Home waits a beat so closing the app keeps
        // its frames (0 ms on fast phones).
        val delay = com.rovian.forma.perf.HyperOH.profile.postResumeDelayMs
        if (delay <= 0L) { app.platform.onResume(); app.store.wakeUp() }
        else window.decorView.postDelayed({ if (!isFinishing) { app.platform.onResume(); app.store.wakeUp() } }, delay)
    }
    override fun onPause() { HyperOhAndroid.detach(this); super.onPause() }
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean { HyperOhAndroid.noteTouch(ev); return super.dispatchTouchEvent(ev) }

    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); app.platform.trimMemory(level) }
    @Suppress("DEPRECATION")
    override fun onLowMemory() { super.onLowMemory(); app.platform.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) }
    override fun onDestroy() { if (app.platform.host === this) app.platform.host = null; super.onDestroy() }

    // ---- ActivityHost ---------------------------------------------------------------------

    override fun pickImage(onPicked: (Uri?) -> Unit) {
        onImage = onPicked
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    override fun voice(onResult: (String) -> Unit) {
        onVoice = onResult
        try {
            voiceLauncher.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask Nebula"))
        } catch (_: Throwable) { onVoice = null }
    }

    override fun requestRuntime(permission: String, onResult: (Boolean) -> Unit) {
        onPermission = onResult
        permissionLauncher.launch(permission)
    }

    override fun requestRole(intent: Intent) {
        try { roleLauncher.launch(intent) } catch (_: Throwable) { app.platform.openHomeSettings() }
    }

    override fun pickWidget(appWidgetId: Int, onDone: (Boolean) -> Unit) {
        pendingWidgetId = appWidgetId
        onWidget = onDone
        try {
            widgetPick.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        } catch (_: Throwable) { onWidget = null; onDone(false) }
    }

    override fun start(intent: Intent) {
        startActivity(intent)
    }
}

/**
 * EXO theme contract: Rovian apps that hold com.rovian.exo.permission.READ_THEME can read the
 * current theme tokens as JSON (one row, column "json"), versioned so apps ignore what they
 * don't understand.
 */
class ThemeProvider : ContentProvider() {
    companion object { val URI: Uri = Uri.parse("content://com.rovian.forma.exo.theme/current") }
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val json = try { File(context!!.filesDir, "exo-theme.json").readText() } catch (_: Throwable) { "{}" }
        return MatrixCursor(arrayOf("version", "json")).apply { addRow(arrayOf<Any>(1, json)) }
    }
    override fun getType(uri: Uri) = "application/json"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
