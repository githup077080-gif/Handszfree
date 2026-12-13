package com.example.data.cloud

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()

fun classifyFirestoreUserMessage(error: Throwable): String {
    val firestoreError = extractFirestoreException(error)
    val rawMessage = firestoreError?.message ?: error.message.orEmpty()

    if ("Quota exceeded" in rawMessage) {
        return "Cloud Firestore daily free-tier quota exceeded. Changes remain saved in local Room storage; quota resets tomorrow."
    }

    return when (firestoreError?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Cloud sync permission denied. Please verify your Google Sign-In session."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Offline — changes saved locally and queued for automatic cloud sync."
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Cloud sync timed out — changes saved locally and will retry automatically."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Session expired. Please sign in with Google again to sync."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Cloud quota limit reached. Local Room storage remains active."
        else -> firestoreError?.localizedMessage
            ?: error.localizedMessage
            ?: "Cloud sync temporarily unavailable; changes saved locally."
    }
}
