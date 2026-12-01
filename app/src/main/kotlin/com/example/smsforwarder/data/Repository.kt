package com.example.smsforwarder.data

import com.example.smsforwarder.util.Privacy

data class SmsInfo(
    val from: String,
    val body: String,
    val slot: Int,
    val subscriptionId: Int,
    val time: Long
)

class Repository(private val dao: ForwarderDao) {

    val channels = dao.channels()
    val rules = dao.rulesWithChannels()
    val logs = dao.logs()

    suspend fun log(message: String) {
        dao.insertLog(EventLog(text = Privacy.maskText(message)))
        dao.pruneLogs()
    }

    suspend fun saveChannel(channel: ChannelEntity): Long = if (channel.id == 0L) {
        dao.insertChannel(channel)
    } else {
        dao.updateChannel(channel)
        channel.id
    }

    suspend fun deleteChannel(channel: ChannelEntity) = dao.deleteChannel(channel)

    suspend fun saveRule(rule: RuleEntity, channelIds: Set<Long>) =
        dao.saveRule(rule, channelIds)

    suspend fun deleteRule(rule: RuleEntity) = dao.deleteRuleCascade(rule)

    /** 按卡槽 + 关键字命中的所有启用渠道（去重） */
    suspend fun channelsFor(sms: SmsInfo): List<ChannelEntity> {
        val result = LinkedHashSet<ChannelEntity>()
        for (item in dao.enabledRules()) {
            val rule = item.rule
            if (rule.slot != -1 && rule.slot != sms.slot) continue
            if (!matchesKeyword(rule.keyword, sms.body)) continue
            item.channels.filter { it.enabled }.forEach(result::add)
        }
        return result.toList()
    }

    private fun matchesKeyword(keyword: String, body: String): Boolean {
        val words = keyword.split('，', ',', ';', '；').map { it.trim() }.filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        return words.any { body.contains(it, ignoreCase = true) }
    }
}
