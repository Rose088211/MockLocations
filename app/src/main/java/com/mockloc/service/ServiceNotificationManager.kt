package com.mockloc.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mockloc.R
import timber.log.Timber

class ServiceNotificationManager(
    private val service: android.app.Service,
    private val onShowJoystick: () -> Unit,
    private val onHideJoystick: () -> Unit
) {

    companion object {
        const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "location_service"
        private const val NOTE_ACTION_SHOW = "com.mockloc.action.SHOW_JOYSTICK"
        private const val NOTE_ACTION_HIDE = "com.mockloc.action.HIDE_JOYSTICK"
    }

    private lateinit var noteActionReceiver: NoteActionReceiver

    // ✅ 修复：移除重复的渠道创建逻辑，渠道已在 VirtualLocationApp 中创建
    // fun createNotificationChannel() { ... } 已删除

    fun createNotification(): Notification {
        val clickPI = PendingIntent.getActivity(service, 1,
            Intent(Intent.ACTION_VIEW).setClassName(service.packageName, "com.mockloc.ui.main.MainActivity"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val showPI = PendingIntent.getBroadcast(service, 0, Intent(NOTE_ACTION_SHOW), PendingIntent.FLAG_IMMUTABLE)
        val hidePI = PendingIntent.getBroadcast(service, 0, Intent(NOTE_ACTION_HIDE), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(service, CHANNEL_ID)
            .setContentTitle(service.getString(R.string.app_name))
            .setContentText(service.getString(R.string.simulating))
            .setSmallIcon(R.drawable.ic_my_location)
            .setContentIntent(clickPI)
            .addAction(NotificationCompat.Action(null, service.getString(R.string.notification_show_joystick), showPI))
            .addAction(NotificationCompat.Action(null, service.getString(R.string.notification_hide_joystick), hidePI))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun startForeground() {
        try {
            // ✅ 修复：不再调用 createNotificationChannel()，渠道已在 VirtualLocationApp 中创建
            service.startForeground(NOTIFICATION_ID, createNotification())
        } catch (e: Exception) {
            Timber.e(e, "startForeground failed")
        }
    }

    fun registerNoteActionReceiver() {
        try {
            noteActionReceiver = NoteActionReceiver()
            val filter = IntentFilter().apply { addAction(NOTE_ACTION_SHOW); addAction(NOTE_ACTION_HIDE) }
            ContextCompat.registerReceiver(service, noteActionReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (e: Exception) {
            Timber.w(t = e, message = "registerNoteActionReceiver failed")
        }
    }

    fun unregisterNoteActionReceiver() {
        try { service.unregisterReceiver(noteActionReceiver) } catch (e: Exception) { Timber.w(e) }
    }

    inner class NoteActionReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                NOTE_ACTION_SHOW -> onShowJoystick()
                NOTE_ACTION_HIDE -> onHideJoystick()
            }
        }
    }
}
