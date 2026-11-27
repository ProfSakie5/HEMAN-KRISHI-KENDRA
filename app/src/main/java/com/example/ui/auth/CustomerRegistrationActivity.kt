package com.example.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.R
import com.example.data.firebase.FirebaseRepository
import com.example.data.firebase.FirestoreErrorHandler
import com.example.data.model.IndianStates
import com.example.databinding.ActivityCustomerRegistrationBinding
import com.example.domain.validation.InputValidator
import com.example.ui.common.BaseThemedActivity
import kotlinx.coroutines.launch

class CustomerRegistrationActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityCustomerRegistrationBinding
    private var selectedStateName: String = ""
    private var isSaving: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val currentUser = appContainer.sessionManager.currentUser
        if (currentUser == null) {
            startActivity(LoginActivity.createClearTaskIntent(this))
            finish()
            return
        }

        binding = ActivityCustomerRegistrationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbarRegistration)
        applyBottomSystemBarInsets(binding.scrollRegistration)

        setupStateDropdown()
        prefillFromAuthenticatedUser()

        binding.btnSaveRegistration.setOnClickListener { saveRegistration() }
        binding.btnSwitchAccount.setOnClickListener { signOutAndReturnToLogin() }
    }

    private fun setupStateDropdown() {
        val states = IndianStates.ALL
        val labels = states.map { it.displayLabel() }
        binding.actvRegState.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        )
        binding.actvRegState.setOnItemClickListener { _, _, position, _ ->
            selectedStateName = states[position].name
            binding.tilRegState.error = null
        }
    }

    private fun prefillFromAuthenticatedUser() {
        val user = appContainer.sessionManager.currentUser ?: return
        user.displayName?.takeIf { it.isNotBlank() }?.let {
            binding.etRegFullName.setText(it)
        }
        user.email?.takeIf { it.isNotBlank() }?.let {
            binding.etRegEmail.setText(it)
        }
        val verifiedPhone = user.phoneNumber?.trim().orEmpty()
        if (verifiedPhone.isNotBlank()) {
            binding.etRegPhone.setText(verifiedPhone)
            binding.etRegPhone.isEnabled = false
            binding.tilRegPhone.helperText = "Verified via Firebase Phone OTP"
        } else {
            binding.tilRegPhone.helperText = "Include country code (e.g., +919876543210) or 10-digit Indian number"
        }
    }

    private fun saveRegistration() {
        if (isSaving) return
        clearFieldErrors()

        val fullName = binding.etRegFullName.text?.toString().orEmpty().trim()
        val phone = binding.etRegPhone.text?.toString().orEmpty().trim()
        val email = binding.etRegEmail.text?.toString().orEmpty().trim()
        val deliveryAddress = binding.etRegAddress.text?.toString().orEmpty().trim()
        val city = binding.etRegCity.text?.toString().orEmpty().trim()
        val state = selectedStateName.ifBlank {
            binding.actvRegState.text?.toString().orEmpty().substringBefore(" (").trim()
        }
        val pinCode = binding.etRegPinCode.text?.toString().orEmpty().trim()

        val nameCheck = InputValidator.validateName(fullName, "Full name")
        if (!nameCheck.isValid) {
            binding.tilRegFullName.error = nameCheck.errorMessage
            return
        }
        val normalizedPhone = FirebaseRepository.normalizePhoneForFirestore(phone)
        if (!Regex("^\\+?[0-9]{7,18}$").matches(normalizedPhone)) {
            binding.tilRegPhone.error = "Enter a valid mobile number (e.g., +919876543210)."
            return
        }
        val emailCheck = InputValidator.validateOptionalEmail(email)
        if (!emailCheck.isValid) {
            binding.tilRegEmail.error = emailCheck.errorMessage
            return
        }
        if (deliveryAddress.length < 4 || deliveryAddress.length > 300) {
            binding.tilRegAddress.error = "Enter complete delivery address (4 to 300 characters)."
            return
        }
        if (city.length < 2 || city.length > 80) {
            binding.tilRegCity.error = "Enter a valid city, town, or village name."
            return
        }
        if (state.length < 2) {
            binding.tilRegState.error = "Select your delivery state."
            return
        }
        val pinCheck = InputValidator.validatePincode(pinCode)
        if (!pinCheck.isValid) {
            binding.tilRegPinCode.error = pinCheck.errorMessage
            return
        }

        setLoadingState(true)
        lifecycleScope.launch {
            val result = appContainer.sessionManager.registerCustomerProfile(
                fullName = fullName,
                phoneNumber = normalizedPhone,
                email = email,
                deliveryAddress = deliveryAddress,
                city = city,
                state = state,
                pinCode = pinCode
            )
            if (result.isSuccess) {
                val intent = Intent(this@CustomerRegistrationActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            } else {
                setLoadingState(false)
                val err = result.exceptionOrNull()
                showError(
                    if (err != null) FirestoreErrorHandler.toUserFriendlyMessage(err)
                    else "Unable to save customer profile. Please try again."
                )
            }
        }
    }

    private fun signOutAndReturnToLogin() {
        if (isSaving) return
        setLoadingState(true)
        lifecycleScope.launch {
            appContainer.sessionManager.logout(this@CustomerRegistrationActivity)
            startActivity(LoginActivity.createClearTaskIntent(this@CustomerRegistrationActivity))
            finish()
        }
    }

    private fun clearFieldErrors() {
        binding.cardRegError.visibility = View.GONE
        binding.tilRegFullName.error = null
        binding.tilRegPhone.error = null
        binding.tilRegEmail.error = null
        binding.tilRegAddress.error = null
        binding.tilRegCity.error = null
        binding.tilRegState.error = null
        binding.tilRegPinCode.error = null
    }

    private fun showError(message: String) {
        binding.tvRegError.text = message
        binding.cardRegError.visibility = View.VISIBLE
    }

    private fun setLoadingState(loading: Boolean) {
        isSaving = loading
        binding.progressReg.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnSaveRegistration.isEnabled = !loading
        binding.btnSwitchAccount.isEnabled = !loading
        binding.btnSaveRegistration.text = if (loading) {
            getString(R.string.auth_reg_saving)
        } else {
            getString(R.string.auth_reg_save_btn)
        }
    }
}
