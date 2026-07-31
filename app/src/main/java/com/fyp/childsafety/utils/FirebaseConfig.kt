package com.fyp.childsafety.utils

import com.google.firebase.Firebase
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.database

object FirebaseConfig {

    // ── Your exact database URL from Firebase Console ──
    private const val DATABASE_URL =
        "https://childsafety-app-default-rtdb.asia-southeast1.firebasedatabase.app"

    // Call this instead of Firebase.database.reference everywhere in your app
    val db: DatabaseReference by lazy {
        Firebase.database(DATABASE_URL).reference
    }
}