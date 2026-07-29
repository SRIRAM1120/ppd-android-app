package com.example.siramapp

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

object AppCheckInstaller {
    fun install(app: FirebaseApp) {
        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        Log.i(
            "VeraLabFirebase",
            "Firebase App Check uses the debug provider. Register the Logcat debug token " +
                "in Firebase Console before enabling enforcement."
        )
    }
}
