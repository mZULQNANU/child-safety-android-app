package com.fyp.childsafety.utils

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.database

object FirebaseHelper {

    // Call this everywhere instead of Firebase.database.reference directly
    // It automatically adds the family ID to every path
    fun familyRef(context: Context): DatabaseReference {
        val familyId = SharedPrefsHelper.getFamilyId(context)
        return Firebase.database.reference
            .child("families")
            .child(familyId)
    }
}