package com.rovian.forma

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.rovian.forma.model.FormaNotification
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.MediaState
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Reads notifications and media sessions the user explicitly allowed (Notification access).
 * Rovian shows them in its own notification centre; it doesn't replace Android's shade.
 */
class NotificationListener : NotificationListenerService() {

    companion object {
        val notifications = MutableStateFlow<List<FormaNotification>>(emptyList())
        val media = MutableStateFlow<MediaState?>(null)
        @Volatile var instance: NotificationListener? = null
        private val raw = HashMap<String, StatusBarNotification>()
        private var controller: MediaController? = null

        fun component(ctx: Context) = ComponentName(ctx, NotificationListener::class.java)

        fun sbn(key: String): StatusBarNotification? = synchronized(raw) { raw[key] }

        fun mediaAction(ctx: Context, action: MediaAction) {
            val c = controller ?: return
            val t = c.transportControls
            when (action) {
                MediaAction.PLAY_PAUSE -> if (c.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause() else t.play()
                MediaAction.NEXT -> t.skipToNext()
                MediaAction.PREVIOUS -> t.skipToPrevious()
                MediaAction.OPEN -> c.sessionActivity?.send() ?: ctx.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(it)
                }
            }
        }
    }

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pickController(list ?: emptyList()) }
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishMedia()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishMedia()
        override fun onSessionDestroyed() { controller = null; media.value = null }
    }

    override fun onListenerConnected() {
        instance = this
        try {
            val list = activeNotifications ?: emptyArray()
            synchronized(raw) { raw.clear(); list.forEach { raw[it.key] = it } }
            publish()
        } catch (_: Throwable) {}
        try {
            val msm = getSystemService(MediaSessionManager::class.java)
            msm.addOnActiveSessionsChangedListener(sessionListener, component(this))
            pickController(msm.getActiveSessions(component(this)))
        } catch (_: Throwable) {}
    }

    override fun onListenerDisconnected() {
        instance = null
        try { getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionListener) } catch (_: Throwable) {}
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        synchronized(raw) { raw[sbn.key] = sbn }
        publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        synchronized(raw) { raw.remove(sbn.key) }
        publish()
    }

    private fun pickController(list: List<MediaController>) {
        controller?.unregisterCallback(callback)
        controller = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        controller?.registerCallback(callback)
        publishMedia()
    }

    private fun publishMedia() {
        val c = controller
        val md = c?.metadata
        if (c == null || md == null) { media.value = null; return }
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) { media.value = null; return }
        val label = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(c.packageName, 0)).toString() } catch (_: Throwable) { c.packageName }
        media.value = MediaState(
            title = title,
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            app = label, packageName = c.packageName,
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            positionMs = c.playbackState?.position ?: 0,
            durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
        )
    }

    private fun publish() {
        val list = synchronized(raw) { raw.values.toList() }
        notifications.value = list.filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 && it.packageName != packageName }
            .mapNotNull { map(it) }.sortedByDescending { it.time }
    }

    private fun map(s: StatusBarNotification): FormaNotification? {
        val n = s.notification
        val ex: Bundle = n.extras ?: return null
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        if (title.isBlank() && text.isBlank()) return null
        val label = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(s.packageName, 0)).toString() } catch (_: Throwable) { s.packageName }
        val actions = n.actions?.mapIndexedNotNull { i, a ->
            if (a.remoteInputs?.isNotEmpty() == true) "reply:$i" else a.title?.toString()?.let { "$i:$it" }
        } ?: emptyList()
        val conversation = n.category == Notification.CATEGORY_MESSAGE || ex.containsKey(Notification.EXTRA_MESSAGES)
        return FormaNotification(
            key = s.key, appKey = s.packageName, packageName = s.packageName, appLabel = label,
            title = title, text = text, time = s.postTime, isOngoing = s.isOngoing, category = n.category,
            actions = actions, conversation = conversation,
        )
    }

    fun dismiss(key: String) = try { cancelNotification(key) } catch (_: Throwable) {}

    fun reply(key: String, text: String): Boolean {
        val s = sbn(key) ?: return false
        val action = s.notification.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true } ?: return false
        return try {
            val intent = Intent()
            val results = Bundle()
            action.remoteInputs.forEach { results.putCharSequence(it.resultKey, text) }
            RemoteInput.addResultsToIntent(action.remoteInputs, intent, results)
            action.actionIntent.send(this, 0, intent)
            true
        } catch (_: Throwable) { false }
    }
}
