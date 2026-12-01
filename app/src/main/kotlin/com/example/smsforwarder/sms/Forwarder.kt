package com.example.smsforwarder.sms

import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.smsforwarder.SmsForwarderApp
import com.example.smsforwarder.data.SmsInfo
import com.example.smsforwarder.util.Privacy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.Collections
import java.util.LinkedHashMap

object Forwarder {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 静态广播、动态广播、短信库监听可能同时拿到同一条短信，5 秒内相同内容只处理一次
    private val recent = Collections.synchronizedMap(LinkedHashMap<String, Long>())

    suspend fun handle(context: Context, intent: Intent) {
        try {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isNullOrEmpty()) return
            val from = messages.first().displayOriginatingAddress.orEmpty()
            val body = messages.joinToString("") { it.messageBody.orEmpty() }
            val (slot, subId) = SimUtils.resolveSlot(context, intent)
            process(context, SmsInfo(from, body, slot, subId, System.currentTimeMillis()))
        } catch (e: Exception) {
            Log.e(TAG, "解析短信广播失败", e)
        }
    }

    suspend fun process(context: Context, sms: SmsInfo) {
        if (!shouldProcess("${sms.from}|${sms.body}|${sms.slot}")) return
        try {
            val repo = SmsForwarderApp.repository(context)
            repo.log("收到短信 ${SimUtils.label(sms.slot)} · ${Privacy.maskNumber(sms.from)} · ${Privacy.maskText(sms.body.take(60))}")

            val channels = repo.channelsFor(sms)
            if (channels.isEmpty()) {
                repo.log("未命中任何规则或渠道，未转发")
                return
            }
            channels.forEach { channel ->
                val result = runCatching { ChannelSender.send(channel, sms) }
                repo.log(
                    if (result.isSuccess) "已转发到 ${channel.name}"
                    else "转发失败 ${channel.name}：${result.exceptionOrNull()?.message}"
                )
                result.exceptionOrNull()?.let { Log.e(TAG, "转发到 ${channel.name} 失败", it) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "处理短信失败", e)
        }
    }

    private fun shouldProcess(key: String): Boolean {
        val now = System.currentTimeMillis()
        var allowed = false
        synchronized(recent) {
            val iterator = recent.entries.iterator()
            while (iterator.hasNext()) {
                if (now - iterator.next().value > 5_000) iterator.remove()
            }
            if (!recent.containsKey(key)) {
                recent[key] = now
                allowed = true
            }
        }
        return allowed
    }

    private const val TAG = "SmsForwarder"
}
