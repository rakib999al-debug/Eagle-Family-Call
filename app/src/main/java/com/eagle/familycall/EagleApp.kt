package com.eagle.familycall

import android.app.Application
import com.google.firebase.FirebaseApp

class EagleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
    }
}
