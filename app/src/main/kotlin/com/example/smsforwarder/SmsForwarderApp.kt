package com.example.smsforwarder

import android.app.Application
import android.content.Context
import com.example.smsforwarder.data.AppDatabase
import com.example.smsforwarder.data.Repository

class SmsForwarderApp : Application() {

    val repository: Repository by lazy { Repository(AppDatabase.get(this).dao()) }

    companion object {
        fun repository(context: Context): Repository =
            (context.applicationContext as SmsForwarderApp).repository
    }
}
