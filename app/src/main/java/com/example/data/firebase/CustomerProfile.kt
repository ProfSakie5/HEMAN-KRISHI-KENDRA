package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Cloud Firestore document model for `/customers/{uid}`.
 *
 * All properties have default values for Firestore no-arg reflection, and `@Keep` /
 * `@IgnoreExtraProperties` protect release builds and schema evolution.
 * `uid` is an explicit required document field (not `@DocumentId`) matching `firestore.rules`.
 */
@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    val uid: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val deliveryAddress: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isComplete(): Boolean {
        return uid.isNotBlank() &&
            fullName.trim().length >= 2 &&
            phoneNumber.trim().length >= 7 &&
            deliveryAddress.trim().length >= 4 &&
            city.trim().length >= 2 &&
            state.trim().length >= 2 &&
            pinCode.trim().length == 6
    }
}
