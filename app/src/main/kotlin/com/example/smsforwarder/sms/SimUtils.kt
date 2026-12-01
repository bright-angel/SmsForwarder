package com.example.smsforwarder.sms

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.telephony.SubscriptionManager
import com.example.smsforwarder.R

object SimUtils {

    /** 从短信广播中解析卡槽：优先 slot 附加字段，其次用 subscriptionId 反查 */
    @SuppressLint("MissingPermission")
    fun resolveSlot(context: Context, intent: Intent): Pair<Int, Int> {
        val subId = intent.getIntExtra(
            "subscription",
            intent.getIntExtra("simId", intent.getIntExtra("phone", -1))
        )
        var slot = intent.getIntExtra("slot", -1)
        if (slot !in 0..1) slot = slotForSubscription(context, subId)
        if (slot !in 0..1 && subId >= 0) slot = 0 // 单卡兜底
        return slot to subId
    }

    @SuppressLint("MissingPermission")
    fun slotForSubscription(context: Context, subId: Int): Int = try {
        val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        manager?.activeSubscriptionInfoList
            ?.firstOrNull { it.subscriptionId == subId }
            ?.simSlotIndex ?: -1
    } catch (e: Exception) {
        -1
    }

    fun label(slot: Int): String = when (slot) {
        0 -> "SIM1"
        1 -> "SIM2"
        else -> "未知卡槽"
    }

    @SuppressLint("MissingPermission")
    fun describe(context: Context): String = try {
        val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val list = manager?.activeSubscriptionInfoList
        if (list.isNullOrEmpty()) {
            context.getString(R.string.sim_empty)
        } else {
            list.joinToString("\n") {
                "${label(it.simSlotIndex)} · ${it.carrierName} (subId=${it.subscriptionId})"
            }
        }
    } catch (e: Exception) {
        context.getString(R.string.sim_denied)
    }
}
