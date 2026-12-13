package com.example.data.cloud

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

private const val TAG = "FirebaseRuntime"
private const val FIRESTORE_DB_ID_RES = "firestore_database_id"

/**
 * Centralized, crash-safe Firebase availability and instance resolver.
 * Never invents configuration or bypasses Google Sign-In when Firebase is configured,
 * while ensuring the app does not crash at startup if google-services.json is absent.
 */
object FirebaseRuntime {

    fun ensureInitialized(context: Context): FirebaseApp? {
        val appContext = context.applicationContext ?: context
        return try {
            FirebaseApp.getApps(appContext).firstOrNull()
                ?: FirebaseApp.initializeApp(appContext)
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseApp is not initialized or missing configuration.", e)
            null
        }
    }

    fun isAvailable(context: Context): Boolean = ensureInitialized(context) != null

    fun getAuthOrNull(context: Context): FirebaseAuth? {
        val app = ensureInitialized(context) ?: return null
        return try {
            FirebaseAuth.getInstance(app)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to obtain FirebaseAuth instance.", e)
            null
        }
    }

    @SuppressLint("DiscouragedApi")
    fun resolveFirestoreDatabaseId(context: Context): String? {
        val appContext = context.applicationContext ?: context
        val resId = appContext.resources.getIdentifier(
            FIRESTORE_DB_ID_RES,
            "string",
            appContext.packageName
        )
        if (resId == 0) return null
        return try {
            appContext.getString(resId).trim().takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read firestore_database_id string resource.", e)
            null
        }
    }

    fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
        val app = ensureInitialized(context) ?: return null
        val databaseId = resolveFirestoreDatabaseId(context)
        if (databaseId == null) {
            Log.e(TAG, "Named Firestore database ID resource ($FIRESTORE_DB_ID_RES) missing.")
            return null
        }
        return try {
            FirebaseFirestore.getInstance(app, databaseId).also { db ->
                try {
                    db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(persistentCacheSettings { })
                        .build()
                } catch (_: IllegalStateException) {
                    // Firestore instance already active; settings remain locked.
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to obtain FirebaseFirestore instance for DB '$databaseId'.", e)
            null
        }
    }
}
