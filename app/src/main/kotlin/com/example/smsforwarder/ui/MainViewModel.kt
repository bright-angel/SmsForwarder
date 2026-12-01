package com.example.smsforwarder.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.smsforwarder.SmsForwarderApp
import com.example.smsforwarder.data.ChannelEntity
import com.example.smsforwarder.data.RuleEntity
import com.example.smsforwarder.data.SmsInfo
import com.example.smsforwarder.sms.ChannelSender

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = getApplication<SmsForwarderApp>().repository

    val channels = repository.channels
    val rules = repository.rules
    val logs = repository.logs

    suspend fun saveChannel(channel: ChannelEntity) = repository.saveChannel(channel)
    suspend fun deleteChannel(channel: ChannelEntity) = repository.deleteChannel(channel)
    suspend fun saveRule(rule: RuleEntity, channelIds: Set<Long>) =
        repository.saveRule(rule, channelIds)
    suspend fun deleteRule(rule: RuleEntity) = repository.deleteRule(rule)

    suspend fun testChannel(channel: ChannelEntity) = ChannelSender.send(
        channel,
        SmsInfo("13800138000", "这是一条测试短信", 0, -1, System.currentTimeMillis())
    )
}
