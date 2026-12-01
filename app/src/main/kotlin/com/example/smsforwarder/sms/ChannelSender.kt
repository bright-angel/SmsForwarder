package com.example.smsforwarder.sms

import com.example.smsforwarder.data.ChannelEntity
import com.example.smsforwarder.data.SmsInfo
import com.example.smsforwarder.util.Privacy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object ChannelSender {

    suspend fun send(channel: ChannelEntity, sms: SmsInfo) = withContext(Dispatchers.IO) {
        val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(sms.time))
        val safeFrom = Privacy.maskNumber(sms.from)
        val safeBody = Privacy.maskText(sms.body)
        val text = "短信转发 · ${SimUtils.label(sms.slot)}\n时间：$time\n号码：$safeFrom\n内容：$safeBody"

        val (url, body) = when (channel.type) {
            "dingtalk" -> dingTalk(channel, text)
            else -> custom(channel, sms, text)
        }
        post(url, body.toString())
    }

    private fun dingTalk(channel: ChannelEntity, text: String): Pair<String, JSONObject> {
        var url = channel.url.trim()
        if (!url.startsWith("http")) url = "https://oapi.dingtalk.com/robot/send?access_token=$url"

        if (channel.secret.isNotBlank()) {
            val timestamp = System.currentTimeMillis()
            val stringToSign = "$timestamp\n${channel.secret}"
            val sign = URLEncoder.encode(hmacSha256(channel.secret, stringToSign), "UTF-8")
            url += "&timestamp=$timestamp&sign=$sign"
        }

        val body = JSONObject()
            .put("msgtype", "markdown")
            .put("markdown", JSONObject().put("title", "短信转发").put("text", text))
        return url to body
    }

    private fun custom(channel: ChannelEntity, sms: SmsInfo, text: String): Pair<String, JSONObject> {
        val body = JSONObject()
            .put("type", "sms")
            .put("slot", SimUtils.label(sms.slot))
            .put("simSlot", sms.slot)
            .put("from", Privacy.maskNumber(sms.from))
            .put("content", Privacy.maskText(sms.body))
            .put("timestamp", sms.time)
            .put("text", text)
        return channel.url.trim() to body
    }

    private fun hmacSha256(secret: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return android.util.Base64.encodeToString(
            mac.doFinal(data.toByteArray(Charsets.UTF_8)),
            android.util.Base64.NO_WRAP
        )
    }

    private fun post(url: String, body: String) {
        if (url.isBlank()) throw IOException("Webhook 地址为空")
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.doOutput = true
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }
        connection.disconnect()
        if (code !in 200..299) throw IOException("HTTP $code: $response")
    }
}
