package com.example.data.firebase

import android.content.Context
import com.example.data.local.entity.CustomerProfileEntity
import com.example.data.local.entity.DeliveryAddressEntity
import com.example.data.model.IndianStates
import com.example.data.repository.CommerceRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow

sealed interface PostAuthDestination {
    data object Login : PostAuthDestination
    data class CustomerRegistration(val user: FirebaseUser) : PostAuthDestination
    data class Home(val user: FirebaseUser, val profile: CustomerProfile) : PostAuthDestination
    data class Error(val message: String) : PostAuthDestination
}

/**
 * Manages customer session routing, Cloud Firestore <-> Room profile synchronization,
 * logout teardown, and complete account + personal data deletion workflows.
 */
class SessionManager(
    val authManager: AuthManager,
    val firebaseRepository: FirebaseRepository,
    private val commerceRepository: CommerceRepository
) {
    val currentUser: FirebaseUser?
        get() = authManager.currentUser

    val currentUserId: String?
        get() = authManager.currentUserId

    fun observeAuthState(): Flow<FirebaseUser?> = authManager.observeAuthState()

    /**
     * Checks current Firebase Authentication status and whether a completed customer profile
     * exists in Cloud Firestore `/customers/{uid}`.
     */
    suspend fun resolvePostAuthDestination(): PostAuthDestination {
        val user = authManager.currentUser ?: return PostAuthDestination.Login
        val profileResult = firebaseRepository.getCustomerProfile(user.uid)
        if (profileResult.isFailure) {
            val error = profileResult.exceptionOrNull()
            return PostAuthDestination.Error(
                if (error != null) FirestoreErrorHandler.toUserFriendlyMessage(error)
                else "Unable to verify customer profile."
            )
        }
        val profile = profileResult.getOrNull()
        return if (profile != null && profile.isComplete()) {
            syncProfileToLocalStore(profile)
            PostAuthDestination.Home(user, profile)
        } else {
            PostAuthDestination.CustomerRegistration(user)
        }
    }

    /**
     * Mirrors the authoritative Cloud Firestore customer profile into UID-scoped local Room tables
     * so Checkout, Address Book, Orders, and Account screens stay seamless offline and online.
     */
    suspend fun syncProfileToLocalStore(profile: CustomerProfile) {
        val matchedState = IndianStates.ALL.firstOrNull {
            it.name.equals(profile.state, ignoreCase = true) ||
                it.code.equals(profile.state, ignoreCase = true)
        }
        val stateName = matchedState?.name ?: profile.state
        val stateCode = matchedState?.code ?: ""

        commerceRepository.saveProfile(
            CustomerProfileEntity(
                userId = profile.uid,
                fullName = profile.fullName,
                phoneNumber = profile.phoneNumber,
                email = profile.email,
                stateName = stateName,
                stateCode = stateCode,
                buyerGstin = ""
            )
        )

        // Ensure the customer has at least their registered delivery address ready for COD checkout.
        commerceRepository.ensurePrimaryAddressFromProfile(
            userId = profile.uid,
            recipientName = profile.fullName,
            phoneNumber = profile.phoneNumber,
            deliveryAddress = profile.deliveryAddress,
            city = profile.city,
            stateName = stateName,
            stateCode = stateCode,
            pinCode = profile.pinCode
        )
    }

    suspend fun registerCustomerProfile(
        fullName: String,
        phoneNumber: String,
        email: String,
        deliveryAddress: String,
        city: String,
        state: String,
        pinCode: String
    ): Result<CustomerProfile> {
        val result = firebaseRepository.createCustomerProfile(
            fullName = fullName,
            phoneNumber = phoneNumber,
            email = email,
            deliveryAddress = deliveryAddress,
            city = city,
            state = state,
            pinCode = pinCode
        )
        result.getOrNull()?.let { created ->
            syncProfileToLocalStore(created)
        }
        return result
    }

    suspend fun updateCustomerProfileEverywhere(
        fullName: String,
        phoneNumber: String,
        email: String,
        deliveryAddress: String,
        city: String,
        state: String,
        pinCode: String,
        buyerGstin: String
    ): Result<Unit> {
        val uid = authManager.currentUserId
            ?: return Result.failure(IllegalStateException("Customer is not signed in."))

        val existingRemote = firebaseRepository.getCustomerProfile(uid).getOrNull()
        val remoteResult = if (existingRemote != null) {
            firebaseRepository.updateCustomerProfile(
                fullName = fullName,
                phoneNumber = phoneNumber,
                email = email,
                deliveryAddress = deliveryAddress,
                city = city,
                state = state,
                pinCode = pinCode
            )
        } else {
            firebaseRepository.createCustomerProfile(
                fullName = fullName,
                phoneNumber = phoneNumber,
                email = email,
                deliveryAddress = deliveryAddress,
                city = city,
                state = state,
                pinCode = pinCode
            ).map { }
        }

        if (remoteResult.isFailure) return remoteResult

        val matchedState = IndianStates.ALL.firstOrNull {
            it.name.equals(state, ignoreCase = true) || it.code.equals(state, ignoreCase = true)
        }
        commerceRepository.saveProfile(
            CustomerProfileEntity(
                userId = uid,
                fullName = fullName.trim(),
                phoneNumber = FirebaseRepository.normalizePhoneForFirestore(phoneNumber),
                email = email.trim(),
                stateName = matchedState?.name ?: state.trim(),
                stateCode = matchedState?.code ?: "",
                buyerGstin = buyerGstin.trim().uppercase()
            )
        )
        return Result.success(Unit)
    }

    suspend fun logout(context: Context) {
        authManager.signOut(context)
    }

    /**
     * Secure account and data deletion workflow:
     * 1. Verifies recent authentication before deleting data (prevents orphaned partial deletion).
     * 2. Deletes `/customers/{uid}` document in Cloud Firestore.
     * 3. Wipes all UID-scoped local Room records (cart, wishlist, profile, delivery addresses, orders).
     * 4. Deletes the Firebase Authentication account and clears Credential Manager state.
     */
    suspend fun deleteAccountAndData(context: Context): AccountDeleteResult {
        val user = authManager.currentUser
            ?: return AccountDeleteResult.Error("No signed-in customer found.")
        val uid = user.uid

        if (!authManager.isRecentLoginSatisfied()) {
            return AccountDeleteResult.RequiresRecentLogin(
                "For your security, please log out and sign in again before deleting your account and data."
            )
        }

        val firestoreDelete = firebaseRepository.deleteCustomerProfile(uid)
        if (firestoreDelete.isFailure) {
            val err = firestoreDelete.exceptionOrNull()
            return AccountDeleteResult.Error(
                if (err != null) FirestoreErrorHandler.toUserFriendlyMessage(err)
                else "Unable to delete your cloud profile right now."
            )
        }

        commerceRepository.purgeAllLocalDataForUser(uid)
        return authManager.deleteAuthenticatedUser(context)
    }
}
