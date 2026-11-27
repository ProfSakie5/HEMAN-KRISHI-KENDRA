package com.example.data.firebase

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
    WRITE("write")
}

object FirestoreErrorHandler {

    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String?
    ): String {
        val causes = generateSequence(exception) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: exception

        val currentUser = FirebaseAuth.getInstance().currentUser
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
        Log.e(TAG, "Firestore Error: $jsonString")
        return jsonString
    }

    fun toUserFriendlyMessage(exception: Throwable): String {
        val firestoreException = generateSequence(exception) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

        return when (firestoreException?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied. Please verify your details and sign in again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Network unavailable. Please check your internet connection and try again."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Daily database quota reached. Please try again later."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Request timed out. Please check your connection and retry."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session has expired. Please sign in again."
            else -> exception.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Something went wrong while communicating with the server."
        }
    }
}
