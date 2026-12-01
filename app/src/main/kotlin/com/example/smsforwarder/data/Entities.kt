package com.example.smsforwarder.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,        // dingtalk | custom
    val url: String,
    val secret: String = "", // 钉钉加签密钥，可为空
    val enabled: Boolean = true
)

@Entity(tableName = "event_logs")
data class EventLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long = System.currentTimeMillis(),
    val text: String
)

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val slot: Int = -1,      // -1 任意卡, 0 卡1, 1 卡2
    val keyword: String = "",// 逗号分隔，任一命中即转发；为空表示全部
    val enabled: Boolean = true
)

@Entity(
    tableName = "rule_channels",
    primaryKeys = ["ruleId", "channelId"],
    indices = [Index("channelId")],
    foreignKeys = [
        ForeignKey(RuleEntity::class, ["id"], ["ruleId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ChannelEntity::class, ["id"], ["channelId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class RuleChannelCrossRef(val ruleId: Long, val channelId: Long)

data class RuleWithChannels(
    @Embedded val rule: RuleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            RuleChannelCrossRef::class,
            parentColumn = "ruleId",
            entityColumn = "channelId"
        )
    )
    val channels: List<ChannelEntity>
)
