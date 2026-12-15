package com.securecall

import android.app.Application
import android.content.Context
import com.securecall.data.EventLog
import com.securecall.data.Store
import com.securecall.policy.PolicyManager
import com.securecall.security.PinManager

class SecureCallApp : Application() {
    lateinit var store: Store
        private set
    lateinit var events: EventLog
        private set
    lateinit var pin: PinManager
        private set
    lateinit var policy: PolicyManager
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        events = EventLog(store)
        pin = PinManager(store)
        policy = PolicyManager(this, store, events)
    }
}

val Context.sc: SecureCallApp get() = applicationContext as SecureCallApp
