package com.rovian.forma

import android.app.Activity
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.rovian.forma.state.FormaStore
import com.rovian.forma.ui.FormaApp
import com.rovian.forma.ui.FormaNav
import com.rovian.forma.ui.IntelMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Process-wide state, so Rovian survives Activity recreation (rotation, theme changes). */
class FormaApplication : Application() {
    lateinit var platform: AndroidPlatform
    lateinit var store: FormaStore
    val nav = FormaNav()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        HyperOhAndroid.start(this)   // before the platform and store: icon sizes and motion follow the tier
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            // Remember the crash so the next launch offers a recovery screen (and a way back to One UI).
            try { getSharedPreferences("forma-crash", MODE_PRIVATE).edit().putLong("crashedAt", System.currentTimeMillis()).commit() } catch (_: Throwable) {}
            HyperOhAndroid.noteCrash(this)
            previous?.uncaughtException(t, e)
        }
        platform = AndroidPlatform(this)
        store = FormaStore(platform, scope) { System.currentTimeMillis() }
    }
}

class MainActivity : ComponentActivity(), ActivityHost {
    private val app get() = application as FormaApplication
    private var recovery by mutableStateOf(false)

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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        app.platform.host = this
        val crashPrefs = getSharedPreferences("forma-crash", MODE_PRIVATE)
        val crashedAt = crashPrefs.getLong("crashedAt", 0L)
        recovery = crashedAt > 0 && System.currentTimeMillis() - crashedAt < 10 * 60_000L
        crashPrefs.edit().remove("crashedAt").apply()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!app.nav.back() && !isDefaultHome()) { isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true }
            }
        })
        handleIntent(intent, fresh = true)
        setContent { FormaApp(app.store, app.nav, recovery) { recovery = false } }
    }

    private fun isDefaultHome() = app.platform.isDefaultHome() == true

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent, fresh = false)
    }

    private fun handleIntent(intent: Intent?, fresh: Boolean) {
        intent ?: return
        // Used only by the CI smoke test to reach screens without tapping.
        if (intent.getBooleanExtra("forma_demo", false)) app.store.updatePrefs { it.copy(onboarded = true) }
        when (intent.getStringExtra("forma_route")) {
            "home" -> app.nav.home()
            "centre" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Centre(com.rovian.forma.ui.CentreTab.UNIFIED)) }
            "library" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Library) }
            "search" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Search("make the screen darker")) }
            "themes" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Themes) }
            "icons" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.IconStudio) }
            "settings" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Settings(com.rovian.forma.ui.SettingsPage.EXPERIENCE)) }
            "write" -> { app.nav.home(); app.nav.openIntelligence(IntelMode.WRITE, "Dinner is booked for Friday at 19:30 at the Marble Restaurant. i will bring the the cake.") }
            "glance" -> { app.nav.home(); app.nav.homePageRequest = 1 }
            "wallpaper" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.WallpaperStudio) }
            "motion" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Settings(com.rovian.forma.ui.SettingsPage.MOTION)) }
            "apps" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Settings(com.rovian.forma.ui.SettingsPage.APPS)) }
            "exo" -> { app.nav.home(); app.nav.push(com.rovian.forma.ui.Route.Settings(com.rovian.forma.ui.SettingsPage.EXO)) }
        }
        // CI only: a theme and an icon look, so the emulator can photograph Home in each (LOOK:TONE, or "off").
        intent.getStringExtra("forma_theme")?.let { app.store.applyTheme(it) }
        intent.getStringExtra("forma_liquid")?.let { v ->
            if (v == "off") app.store.updatePrefs { it.copy(iconAppearance = com.rovian.forma.model.Prefs().iconAppearance) }
            else runCatching {
                val (look, tone) = v.split(":")
                app.store.updatePrefs { it.copy(iconAppearance = com.rovian.forma.model.IconAppearance.LIQUID,
                    liquidLook = com.rovian.forma.model.LiquidLook.valueOf(look), liquidTone = com.rovian.forma.model.LiquidTone.valueOf(tone)) }
            }
        }
        // CI only: download and check Soreno from its GitHub release (without installing), to test that path for real.
        if (intent.getBooleanExtra("forma_fetch_soreno", false)) app.store.getSoreno(install = false)
        when {
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME) -> if (!fresh) app.nav.home()
            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true -> {
                val uri = if (android.os.Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
                if (uri != null) app.scope.launch {
                    val bmp = withContext(Dispatchers.IO) { app.platform.decode(uri, 1600) }
                    app.nav.openIntelligence(IntelMode.LOOKUP, image = bmp?.asImageBitmap())
                }
            }
            intent.action == Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                val mode = if (Regex("https?://").containsMatchIn(text) || text.length > 400) IntelMode.SUMMARY else IntelMode.WRITE
                app.nav.openIntelligence(mode, text)
            }
            intent.action == Intent.ACTION_PROCESS_TEXT -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString() ?: return
                app.nav.openIntelligence(IntelMode.WRITE, text)
            }
        }
    }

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

    // ---- keyboard (tablets with a keyboard work like a laptop; the list is Shortcuts.all) ----------------------

    override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean {
        if (e.action == android.view.KeyEvent.ACTION_DOWN && e.repeatCount == 0 && shortcut(e)) return true
        return super.dispatchKeyEvent(e)
    }

    private fun shortcut(e: android.view.KeyEvent): Boolean {
        val nav = app.nav
        val mod = e.isCtrlPressed || e.isMetaPressed
        val top = nav.top
        fun open(r: com.rovian.forma.ui.Route) { if (top != r) nav.push(r) }
        when {
            mod && e.keyCode == android.view.KeyEvent.KEYCODE_SPACE -> if (top !is com.rovian.forma.ui.Route.Search) nav.push(com.rovian.forma.ui.Route.Search())
            mod && e.keyCode == android.view.KeyEvent.KEYCODE_COMMA -> open(com.rovian.forma.ui.Route.Settings(com.rovian.forma.ui.SettingsPage.MAIN))
            mod && e.keyCode == android.view.KeyEvent.KEYCODE_L -> open(com.rovian.forma.ui.Route.Library)
            mod && e.keyCode == android.view.KeyEvent.KEYCODE_N -> open(com.rovian.forma.ui.Route.Centre(com.rovian.forma.ui.CentreTab.NOTIFICATIONS))
            mod && e.keyCode == android.view.KeyEvent.KEYCODE_J -> open(com.rovian.forma.ui.Route.Centre(com.rovian.forma.ui.CentreTab.CONTROLS))
            mod && e.keyCode == android.view.KeyEvent.KEYCODE_H -> nav.home()
            !mod && e.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE -> return nav.back()
            // Typing on Home starts a search with what you typed (like Spotlight). Letters and digits only.
            !mod && !e.isAltPressed && top == null && !nav.editMode && app.store.prefs.onboarded &&
                e.device?.let { !it.isVirtual && it.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC } == true -> {
                val c = e.unicodeChar
                if (c == 0 || !Character.isLetterOrDigit(c)) return false
                nav.push(com.rovian.forma.ui.Route.Search(query = String(Character.toChars(c))))
            }
            else -> return false
        }
        return true
    }

    /** Lists Forma's shortcuts in Android's own keyboard shortcut helper (Meta + /). */
    override fun onProvideKeyboardShortcuts(data: MutableList<android.view.KeyboardShortcutGroup>, menu: android.view.Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        val ctrl = android.view.KeyEvent.META_CTRL_ON
        fun k(label: String, code: Int, mods: Int) = android.view.KeyboardShortcutInfo(label, code, mods)
        data.add(android.view.KeyboardShortcutGroup("Rovian Forma", listOf(
            k("Search", android.view.KeyEvent.KEYCODE_SPACE, ctrl),
            k("Settings", android.view.KeyEvent.KEYCODE_COMMA, ctrl),
            k("All apps", android.view.KeyEvent.KEYCODE_L, ctrl),
            k("Notifications", android.view.KeyEvent.KEYCODE_N, ctrl),
            k("Control Centre", android.view.KeyEvent.KEYCODE_J, ctrl),
            k("Home", android.view.KeyEvent.KEYCODE_H, ctrl),
            k("Back", android.view.KeyEvent.KEYCODE_ESCAPE, 0),
        )))
    }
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
