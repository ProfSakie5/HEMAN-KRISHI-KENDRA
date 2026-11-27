package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

sealed interface OtpSendResult {
    data class CodeSent(val verificationId: String, val phoneNumber: String) : OtpSendResult
    data class AutoVerified(val user: FirebaseUser) : OtpSendResult
    data class Error(val message: String) : OtpSendResult
}

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

sealed interface AccountDeleteResult {
    data object Deleted : AccountDeleteResult
    data class RequiresRecentLogin(val message: String) : AccountDeleteResult
    data class Error(val message: String) : AccountDeleteResult
}

/**
 * Coordinates Firebase Authentication for Heman Krishi Kendra:
 * - Phone Number OTP verification via Firebase PhoneAuthProvider (no hardcoded OTPs or bypasses).
 * - Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + `R.string.default_web_client_id`).
 * - Safe sign-out (`NonCancellable` Credential Manager cleanup) and account deletion.
 */
class AuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    // Transient in-memory resend token only — never stored in Firestore or local disk.
    @Volatile
    private var latestResendToken: PhoneAuthProvider.ForceResendingToken? = null

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val currentUserId: String?
        get() = auth.currentUser?.uid

    fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun isGoogleSignInConfigured(context: Context): Boolean {
        return try {
            context.getString(R.string.default_web_client_id).isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun sendOtp(
        activity: Activity,
        e164PhoneNumber: String,
        forceResend: Boolean = false,
        onResult: (OtpSendResult) -> Unit
    ) {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                auth.signInWithCredential(credential)
                    .addOnSuccessListener { result ->
                        val user = result.user
                        if (user != null) {
                            latestResendToken = null
                            onResult(OtpSendResult.AutoVerified(user))
                        } else {
                            onResult(OtpSendResult.Error("Authentication succeeded but no user record was returned."))
                        }
                    }
                    .addOnFailureListener { exception ->
                        Log.w(TAG, "Auto phone credential sign-in failed", exception)
                        onResult(OtpSendResult.Error(mapAuthError(exception)))
                    }
            }

            override fun onVerificationFailed(exception: FirebaseException) {
                Log.w(TAG, "Phone verification failed: ${exception.message}", exception)
                onResult(OtpSendResult.Error(mapAuthError(exception)))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                latestResendToken = token
                onResult(OtpSendResult.CodeSent(verificationId, e164PhoneNumber))
            }
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164PhoneNumber)
            .setTimeout(OTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (forceResend && latestResendToken != null) {
            optionsBuilder.setForceResendingToken(latestResendToken!!)
        }

        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    suspend fun verifyOtpCode(verificationId: String, smsCode: String): Result<FirebaseUser> {
        return try {
            require(verificationId.isNotBlank()) { "Verification session is missing. Please request a new OTP." }
            require(smsCode.length == 6 && smsCode.all { it.isDigit() }) { "Enter the complete 6-digit OTP." }
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("Unable to complete OTP verification."))
            latestResendToken = null
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "OTP verification failed", e)
            Result.failure(IllegalStateException(mapAuthError(e), e))
        }
    }

    /**
     * Interactive Google Sign-In using Jetpack Credential Manager with strictly ONE option
     * (`GetSignInWithGoogleOption`) per `GetCredentialRequest` for Android API 36 stability.
     */
    suspend fun signInWithGoogle(activity: Activity): GoogleSignInResult {
        val clientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return GoogleSignInResult.Error("Google Sign-In is not configured for this build.")
        }
        if (clientId.isBlank()) {
            return GoogleSignInResult.Error("Google Sign-In Web Client ID is missing.")
        }

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return GoogleSignInResult.Error("Google Sign-In succeeded but no Firebase account was returned.")
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("Unsupported credential returned by Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google account available on device: ${e.message}", e)
            GoogleSignInResult.Error("No Google account found on this device. Please sign in with Mobile OTP or add a Google account in device settings.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            GoogleSignInResult.Error(mapAuthError(e))
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            latestResendToken = null
            try {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential manager state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    fun isRecentLoginSatisfied(maxAgeMillis: Long = RECENT_LOGIN_WINDOW_MS): Boolean {
        val lastSignIn = auth.currentUser?.metadata?.lastSignInTimestamp ?: return false
        return (System.currentTimeMillis() - lastSignIn) <= maxAgeMillis
    }

    suspend fun deleteAuthenticatedUser(context: Context): AccountDeleteResult {
        val user = auth.currentUser
            ?: return AccountDeleteResult.Error("No signed-in account found.")
        return try {
            user.delete().await()
            signOut(context)
            AccountDeleteResult.Deleted
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Log.w(TAG, "Recent login required before account deletion", e)
            AccountDeleteResult.RequiresRecentLogin(
                "For security, please log out and sign in again before deleting your account."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete Firebase Auth user", e)
            AccountDeleteResult.Error(mapAuthError(e))
        }
    }

    fun mapAuthError(exception: Throwable): String {
        if (exception is FirebaseNetworkException) {
            return "No internet connection. Please check your network and try again."
        }
        if (exception is FirebaseTooManyRequestsException) {
            return "Too many OTP attempts or SMS quota reached. Please wait a while before trying again."
        }
        if (exception is FirebaseAuthMissingActivityForRecaptchaException) {
            return "Verification could not open security check. Please retry from the login screen."
        }
        if (exception is FirebaseAuthException) {
            return when (exception.errorCode) {
                "ERROR_INVALID_VERIFICATION_CODE" ->
                    "Incorrect 6-digit OTP. Please double-check the code and try again."
                "ERROR_SESSION_EXPIRED" ->
                    "This OTP has expired. Tap Resend OTP to receive a fresh code."
                "ERROR_INVALID_PHONE_NUMBER" ->
                    "Invalid mobile number format. Check your country code and 10-digit number."
                "ERROR_TOO_MANY_REQUESTS", "ERROR_QUOTA_EXCEEDED" ->
                    "SMS quota or attempt limit reached. Please try again later or sign in with Google."
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phone OTP sign-in is not yet enabled in Firebase Console. Enable Phone under Authentication > Sign-in method, or use Google Sign-In."
                "ERROR_APP_NOT_AUTHORIZED", "ERROR_CAPTCHA_CHECK_FAILED", "ERROR_INVALID_APP_CREDENTIAL" ->
                    "App verification failed. Verify SHA-1/SHA-256 certificates and Play Integrity in Firebase Console."
                "ERROR_USER_DISABLED" ->
                    "This customer account has been disabled. Contact Heman Krishi Kendra support."
                "ERROR_REQUIRES_RECENT_LOGIN" ->
                    "Please sign in again to complete this sensitive security action."
                else -> exception.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Authentication failed (${exception.errorCode}). Please try again."
            }
        }
        if (exception is FirebaseAuthInvalidCredentialsException) {
            return "Invalid verification credentials. Please check your input and try again."
        }
        return exception.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Authentication failed. Please try again."
    }

    companion object {
        private const val TAG = "Auth"
        private const val OTP_TIMEOUT_SECONDS = 60L
        private const val RECENT_LOGIN_WINDOW_MS = 4 * 60 * 1000L
    }
}
