package com.example.siramapp

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class VeraLabApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        val app = FirebaseApp.initializeApp(this)
            ?: error("Firebase initialization failed. Check app/google-services.json.")
        AppCheckInstaller.install(app)

        Log.i(
            TAG,
            "Firebase initialized: " +
                "projectId=${app.options.projectId}, " +
                "applicationId=${app.options.applicationId}"
        )
    }

    private companion object {
        const val TAG = "VeraLabFirebase"
    }
}
