package com.example.domain.validation

import com.example.data.model.BusinessConfig
import com.example.domain.gst.GstCalculator

object InputValidator {

    private val PHONE_REGEX = Regex("^[6-9][0-9]{9}$")
    private val PINCODE_REGEX = Regex("^[1-9][0-9]{5}$")
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    data class ValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null
    ) {
        companion object {
            fun ok() = ValidationResult(true, null)
            fun error(msg: String) = ValidationResult(false, msg)
        }
    }

    fun validateName(name: String, fieldLabel: String = "Name"): ValidationResult {
        val trimmed = name.trim()
        return when {
            trimmed.length < 2 -> ValidationResult.error("$fieldLabel must be at least 2 characters.")
            trimmed.length > 80 -> ValidationResult.error("$fieldLabel must be 80 characters or fewer.")
            else -> ValidationResult.ok()
        }
    }

    fun validateIndianPhone(phone: String): ValidationResult {
        val digits = phone.trim().removePrefix("+91").replace(Regex("[\\s-]"), "")
        return if (PHONE_REGEX.matches(digits)) {
            ValidationResult.ok()
        } else {
            ValidationResult.error("Enter a valid 10-digit Indian mobile number starting with 6–9.")
        }
    }

    fun validateOptionalEmail(email: String): ValidationResult {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return ValidationResult.ok()
        return if (EMAIL_REGEX.matches(trimmed)) {
            ValidationResult.ok()
        } else {
            ValidationResult.error("Enter a valid email address or leave blank.")
        }
    }

    fun validatePincode(pincode: String): ValidationResult {
        val trimmed = pincode.trim()
        return if (PINCODE_REGEX.matches(trimmed)) {
            ValidationResult.ok()
        } else {
            ValidationResult.error("Enter a valid 6-digit Indian PIN code.")
        }
    }

    fun validateOptionalGstin(gstin: String): ValidationResult {
        val trimmed = gstin.trim().uppercase()
        if (trimmed.isEmpty()) return ValidationResult.ok()
        return if (GstCalculator.isValidGstin(trimmed)) {
            ValidationResult.ok()
        } else {
            ValidationResult.error("Invalid GSTIN format (expected 15 characters, e.g., 27ABCDE1234F1Z5).")
        }
    }

    fun validateAddressFields(
        recipientName: String,
        phone: String,
        line1: String,
        villageOrCity: String,
        stateCode: String,
        pincode: String
    ): ValidationResult {
        validateName(recipientName, "Recipient name").takeIf { !it.isValid }?.let { return it }
        validateIndianPhone(phone).takeIf { !it.isValid }?.let { return it }
        if (line1.trim().length < 4) {
            return ValidationResult.error("Enter house, farm, or street address (at least 4 characters).")
        }
        if (villageOrCity.trim().length < 2) {
            return ValidationResult.error("Enter village, town, or city name.")
        }
        if (stateCode.trim().length != 2) {
            return ValidationResult.error("Select a valid delivery state for GST calculation.")
        }
        validatePincode(pincode).takeIf { !it.isValid }?.let { return it }
        return ValidationResult.ok()
    }

    fun validateBusinessConfig(config: BusinessConfig): ValidationResult {
        if (config.legalBusinessName.trim().length < 2) {
            return ValidationResult.error("Legal business name cannot be empty.")
        }
        if (config.gstin.isNotBlank()) {
            validateOptionalGstin(config.gstin).takeIf { !it.isValid }?.let { return it }
            if (config.businessStateCode.isNotBlank() &&
                !config.gstin.trim().uppercase().startsWith(config.businessStateCode.trim())
            ) {
                return ValidationResult.error(
                    "First 2 digits of GSTIN must match the selected Business State Code (${config.businessStateCode})."
                )
            }
        }
        if (config.contactPhone.isNotBlank()) {
            validateIndianPhone(config.contactPhone).takeIf { !it.isValid }?.let { return it }
        }
        if (config.contactEmail.isNotBlank()) {
            validateOptionalEmail(config.contactEmail).takeIf { !it.isValid }?.let { return it }
        }
        if (config.shippingChargeInr < 0.0 || config.freeShippingThresholdInr < 0.0) {
            return ValidationResult.error("Shipping values cannot be negative.")
        }
        return ValidationResult.ok()
    }
}
