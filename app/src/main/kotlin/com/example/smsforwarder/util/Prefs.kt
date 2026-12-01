package com.example.smsforwarder.util

import android.content.Context

private const val NAME = "sms_forwarder_prefs"
private const val KEY_SERVICE = "service_enabled"

object Prefs {
    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).getBoolean(KEY_SERVICE, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SERVICE, enabled).apply()
    }
}
