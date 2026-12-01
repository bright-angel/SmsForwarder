package com.example.smsforwarder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import com.example.smsforwarder.MainActivity
import com.example.smsforwarder.R
import com.example.smsforwarder.data.SmsInfo
import com.example.smsforwarder.sms.Forwarder
import com.example.smsforwarder.sms.SimUtils
import kotlinx.coroutines.launch

class ForwarderService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    // 国产 ROM 常拦截静态短信广播，前台服务中动态注册作为主要接收通道
    private val smsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pending = goAsync()
            Forwarder.scope.launch {
                try {
                    Forwarder.handle(context.applicationContext, intent)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    // 部分 ROM 完全不下发短信广播，监听短信库作为兜底通道
    private var lastSmsDate = 0L
    private val smsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            onSmsStoreChanged()
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        lastSmsDate = queryLatestSms()?.time ?: System.currentTimeMillis()
        runCatching {
            contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, smsObserver)
        }
        val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
        filter.addAction(Telephony.Sms.Intents.SMS_DELIVER_ACTION)
        filter.priority = Int.MAX_VALUE
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(smsReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(smsReceiver, filter)
            }
        } catch (e: Exception) {
            android.util.Log.e("SmsForwarder", "动态注册短信接收器失败", e)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(smsReceiver) }
        runCatching { contentResolver.unregisterContentObserver(smsObserver) }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun onSmsStoreChanged() {
        val sms = queryLatestSms() ?: return
        if (sms.time <= lastSmsDate || sms.time < System.currentTimeMillis() - 60_000) return
        lastSmsDate = sms.time
        Forwarder.scope.launch { Forwarder.process(applicationContext, sms) }
    }

    private fun queryLatestSms(): SmsInfo? {
        return try {
            val projection = arrayOf("address", "body", "date", "subscription")
            val cursor = contentResolver.query(
                Telephony.Sms.CONTENT_URI, projection, "type = 1", null, "date DESC"
            ) ?: return null
            cursor.use {
                if (!it.moveToFirst()) return null
                val from = it.getString(it.getColumnIndex("address")).orEmpty()
                val body = it.getString(it.getColumnIndex("body")).orEmpty()
                val date = it.getLong(it.getColumnIndex("date"))
                val subIndex = it.getColumnIndex("subscription")
                val subId = if (subIndex >= 0) it.getInt(subIndex) else -1
                SmsInfo(from, body, SimUtils.slotForSubscription(this, subId), subId, date)
            }
        } catch (e: Exception) {
            android.util.Log.e("SmsForwarder", "读取短信库失败", e)
            null
        }
    }

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "短信转发服务", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val intent = Intent(this, MainActivity::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else PendingIntent.FLAG_UPDATE_CURRENT
        val pending = PendingIntent.getActivity(this, 0, intent, flags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("短信转发服务运行中")
            .setContentText("点击打开管理页面")
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "sms_forwarder"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, ForwarderService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ForwarderService::class.java))
        }
    }
}
