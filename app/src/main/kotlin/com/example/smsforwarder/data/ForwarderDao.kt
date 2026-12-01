package com.example.smsforwarder.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwarderDao {

    @Query("SELECT * FROM channels ORDER BY id DESC")
    fun channels(): Flow<List<ChannelEntity>>

    @Transaction
    @Query("SELECT * FROM rules ORDER BY id DESC")
    fun rulesWithChannels(): Flow<List<RuleWithChannels>>

    @Query("SELECT * FROM event_logs ORDER BY id DESC LIMIT 50")
    fun logs(): Flow<List<EventLog>>

    @Insert
    suspend fun insertLog(log: EventLog)

    @Query("DELETE FROM event_logs WHERE id NOT IN (SELECT id FROM event_logs ORDER BY id DESC LIMIT 50)")
    suspend fun pruneLogs()

    @Transaction
    @Query("SELECT * FROM rules WHERE enabled = 1 ORDER BY id DESC")
    suspend fun enabledRules(): List<RuleWithChannels>

    @Insert
    suspend fun insertChannel(channel: ChannelEntity): Long

    @Update
    suspend fun updateChannel(channel: ChannelEntity)

    @Delete
    suspend fun deleteChannel(channel: ChannelEntity)

    @Insert
    suspend fun insertRule(rule: RuleEntity): Long

    @Update
    suspend fun updateRule(rule: RuleEntity)

    @Delete
    suspend fun deleteRule(rule: RuleEntity)

    @Query("DELETE FROM rule_channels WHERE ruleId = :ruleId")
    suspend fun clearRuleChannels(ruleId: Long)

    @Insert
    suspend fun insertRuleChannels(refs: List<RuleChannelCrossRef>)

    @Transaction
    suspend fun saveRule(rule: RuleEntity, channelIds: Set<Long>) {
        val id = if (rule.id == 0L) insertRule(rule) else {
            updateRule(rule)
            rule.id
        }
        clearRuleChannels(id)
        if (channelIds.isNotEmpty()) {
            insertRuleChannels(channelIds.map { RuleChannelCrossRef(id, it) })
        }
    }

    @Transaction
    suspend fun deleteRuleCascade(rule: RuleEntity) {
        clearRuleChannels(rule.id)
        deleteRule(rule)
    }
}
