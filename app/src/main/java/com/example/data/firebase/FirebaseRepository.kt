package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.domain.validation.InputValidator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore repository for Heman Krishi Kendra customer profiles (`/customers/{uid}`).
 *
 * Always connects to the provisioned named Firestore database via `R.string.firestore_database_id`.
 * Never stores passwords, OTPs, or authentication tokens in Firestore.
 */
class FirebaseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = FirebaseAuth.getInstance()
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Customer must be authenticated before accessing Cloud Firestore.")
        }
        return uid
    }

    fun observeCustomerProfile(userId: String): Flow<CustomerProfile?> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == userId) { "Refusing cross-user profile observation." }
        val path = "$COLLECTION_CUSTOMERS/$userId"
        emitAll(
            db.collection(COLLECTION_CUSTOMERS)
                .document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CustomerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        FirestoreErrorHandler.handleFirestoreError(
                            exceptionToLog,
                            OperationType.GET,
                            path
                        )
                    }
                    throw error
                }
        )
    }

    suspend fun getCustomerProfile(userId: String): Result<CustomerProfile?> {
        val path = "$COLLECTION_CUSTOMERS/$userId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == userId) { "Refusing cross-user profile read." }
            val snapshot = db.collection(COLLECTION_CUSTOMERS)
                .document(userId)
                .get()
                .await()
            val profile = if (snapshot.exists()) {
                snapshot.toObject(
                    CustomerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createCustomerProfile(
        fullName: String,
        phoneNumber: String,
        email: String,
        deliveryAddress: String,
        city: String,
        state: String,
        pinCode: String
    ): Result<CustomerProfile> {
        var docPath = "$COLLECTION_CUSTOMERS/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "$COLLECTION_CUSTOMERS/$uid"
            val normalizedPhone = normalizePhoneForFirestore(phoneNumber)
            val validation = validateCustomerPayload(
                fullName = fullName,
                phoneNumber = normalizedPhone,
                email = email,
                deliveryAddress = deliveryAddress,
                city = city,
                state = state,
                pinCode = pinCode
            )
            if (!validation.isValid) {
                return Result.failure(IllegalArgumentException(validation.errorMessage ?: "Invalid customer profile."))
            }

            val trimmedEmail = email.trim()
            val payload = linkedMapOf<String, Any?>(
                "uid" to uid,
                "fullName" to fullName.trim(),
                "phoneNumber" to normalizedPhone,
                "email" to trimmedEmail.takeIf { it.isNotEmpty() },
                "deliveryAddress" to deliveryAddress.trim(),
                "city" to city.trim(),
                "state" to state.trim(),
                "pinCode" to pinCode.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value as Any }

            db.collection(COLLECTION_CUSTOMERS)
                .document(uid)
                .set(payload)
                .await()

            Result.success(
                CustomerProfile(
                    uid = uid,
                    fullName = fullName.trim(),
                    phoneNumber = normalizedPhone,
                    email = trimmedEmail,
                    deliveryAddress = deliveryAddress.trim(),
                    city = city.trim(),
                    state = state.trim(),
                    pinCode = pinCode.trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCustomerProfile(
        fullName: String,
        phoneNumber: String,
        email: String,
        deliveryAddress: String,
        city: String,
        state: String,
        pinCode: String
    ): Result<Unit> {
        var docPath = "$COLLECTION_CUSTOMERS/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "$COLLECTION_CUSTOMERS/$uid"
            val normalizedPhone = normalizePhoneForFirestore(phoneNumber)
            val validation = validateCustomerPayload(
                fullName = fullName,
                phoneNumber = normalizedPhone,
                email = email,
                deliveryAddress = deliveryAddress,
                city = city,
                state = state,
                pinCode = pinCode
            )
            if (!validation.isValid) {
                return Result.failure(IllegalArgumentException(validation.errorMessage ?: "Invalid customer profile."))
            }

            // Partial update preserving immutable `uid` and `createdAt`
            val updates = mapOf<String, Any>(
                "fullName" to fullName.trim(),
                "phoneNumber" to normalizedPhone,
                "email" to email.trim(),
                "deliveryAddress" to deliveryAddress.trim(),
                "city" to city.trim(),
                "state" to state.trim(),
                "pinCode" to pinCode.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(COLLECTION_CUSTOMERS)
                .document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomerProfile(userId: String): Result<Unit> {
        val docPath = "$COLLECTION_CUSTOMERS/$userId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == userId) { "Refusing cross-user profile deletion." }
            db.collection(COLLECTION_CUSTOMERS)
                .document(userId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_CUSTOMERS = "customers"
        private val FIRESTORE_PHONE_REGEX = Regex("^\\+?[0-9]{7,18}$")

        fun normalizePhoneForFirestore(rawPhone: String): String {
            val stripped = rawPhone.trim().replace(Regex("[\\s\\-()]"), "")
            return when {
                stripped.startsWith("+") -> stripped
                stripped.length == 10 && stripped.all { it.isDigit() } -> "+91$stripped"
                else -> stripped
            }
        }

        fun validateCustomerPayload(
            fullName: String,
            phoneNumber: String,
            email: String,
            deliveryAddress: String,
            city: String,
            state: String,
            pinCode: String
        ): InputValidator.ValidationResult {
            InputValidator.validateName(fullName, "Full name").takeIf { !it.isValid }?.let { return it }
            val normalizedPhone = normalizePhoneForFirestore(phoneNumber)
            if (!FIRESTORE_PHONE_REGEX.matches(normalizedPhone)) {
                return InputValidator.ValidationResult.error("Enter a valid mobile number with country code (e.g., +919876543210).")
            }
            InputValidator.validateOptionalEmail(email).takeIf { !it.isValid }?.let { return it }
            val addr = deliveryAddress.trim()
            if (addr.length < 4 || addr.length > 300) {
                return InputValidator.ValidationResult.error("Delivery address must be between 4 and 300 characters.")
            }
            val trimmedCity = city.trim()
            if (trimmedCity.length < 2 || trimmedCity.length > 80) {
                return InputValidator.ValidationResult.error("City or village name must be between 2 and 80 characters.")
            }
            val trimmedState = state.trim()
            if (trimmedState.length < 2 || trimmedState.length > 80) {
                return InputValidator.ValidationResult.error("Please select a valid state.")
            }
            InputValidator.validatePincode(pinCode).takeIf { !it.isValid }?.let { return it }
            return InputValidator.ValidationResult.ok()
        }
    }
}
