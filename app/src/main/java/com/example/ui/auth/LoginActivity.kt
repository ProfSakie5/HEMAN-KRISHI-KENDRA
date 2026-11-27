package com.example.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.R
import com.example.data.firebase.GoogleSignInResult
import com.example.data.firebase.OtpSendResult
import com.example.data.firebase.PostAuthDestination
import com.example.databinding.ActivityLoginBinding
import com.example.domain.validation.InputValidator
import com.example.ui.common.BaseThemedActivity
import com.example.ui.info.PrivacyPolicyActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class LoginActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityLoginBinding
    private var selectedDialCode: String = "+91"
    private var isBusy: Boolean = false

    private val countryCodes = listOf(
        CountryCodeOption("+91", "+91 (IN)"),
        CountryCodeOption("+977", "+977 (NP)"),
        CountryCodeOption("+880", "+880 (BD)"),
        CountryCodeOption("+94", "+94 (LK)"),
        CountryCodeOption("+971", "+971 (AE)"),
        CountryCodeOption("+44", "+44 (UK)"),
        CountryCodeOption("+1", "+1 (US)")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If already authenticated, route directly based on Firestore profile status.
        if (appContainer.sessionManager.currentUser != null) {
            binding = ActivityLoginBinding.inflate(layoutInflater)
            setContentView(binding.root)
            applyTopSystemBarInsets(binding.loginRootContainer)
            applyBottomSystemBarInsets(binding.loginRootContainer)
            setLoadingState(true, getString(R.string.auth_signing_in))
            routeAuthenticatedUser()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyTopSystemBarInsets(binding.loginRootContainer)
        applyBottomSystemBarInsets(binding.loginRootContainer)

        setupCountryCodeSelector()
        setupGoogleSignInAvailability()
        setupListeners()
    }

    private fun setupCountryCodeSelector() {
        val labels = countryCodes.map { it.label }
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        binding.actvCountryCode.setAdapter(adapter)
        binding.actvCountryCode.setText(selectedDialCode, false)
        binding.actvCountryCode.setOnItemClickListener { _, _, position, _ ->
            selectedDialCode = countryCodes[position].dialCode
            binding.actvCountryCode.setText(selectedDialCode, false)
            binding.tilMobileNumber.error = null
        }
    }

    private fun setupGoogleSignInAvailability() {
        val googleConfigured = appContainer.authManager.isGoogleSignInConfigured(this)
        val visibility = if (googleConfigured) View.VISIBLE else View.GONE
        binding.layoutGoogleDivider.visibility = visibility
        binding.btnGoogleSignIn.visibility = visibility
    }

    private fun setupListeners() {
        binding.etMobileNumber.doAfterTextChanged {
            binding.tilMobileNumber.error = null
            hideError()
        }
        binding.etMobileNumber.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptSendOtp()
                true
            } else {
                false
            }
        }
        binding.btnContinueOtp.setOnClickListener { attemptSendOtp() }
        binding.btnGoogleSignIn.setOnClickListener { attemptGoogleSignIn() }
        binding.btnTermsLink.setOnClickListener { showTermsDialog() }
        binding.btnPrivacyLink.setOnClickListener {
            startActivity(Intent(this, PrivacyPolicyActivity::class.java))
        }
    }

    private fun attemptSendOtp() {
        if (isBusy) return
        hideError()

        val rawDigits = binding.etMobileNumber.text?.toString()
            .orEmpty()
            .trim()
            .replace(Regex("[^0-9]"), "")

        if (selectedDialCode == "+91") {
            val validation = InputValidator.validateIndianPhone(rawDigits)
            if (!validation.isValid) {
                binding.tilMobileNumber.error = validation.errorMessage
                return
            }
        } else if (rawDigits.length !in 7..15) {
            binding.tilMobileNumber.error = "Enter a valid mobile number (7 to 15 digits)."
            return
        }

        val fullE164Phone = "$selectedDialCode$rawDigits"
        setLoadingState(true, getString(R.string.auth_sending_otp))

        appContainer.authManager.sendOtp(
            activity = this,
            e164PhoneNumber = fullE164Phone,
            forceResend = false
        ) { result ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                when (result) {
                    is OtpSendResult.CodeSent -> {
                        setLoadingState(false)
                        startActivity(
                            OtpVerificationActivity.createIntent(
                                context = this,
                                verificationId = result.verificationId,
                                phoneNumber = result.phoneNumber
                            )
                        )
                    }
                    is OtpSendResult.AutoVerified -> {
                        routeAuthenticatedUser()
                    }
                    is OtpSendResult.Error -> {
                        setLoadingState(false)
                        showError(result.message)
                    }
                }
            }
        }
    }

    private fun attemptGoogleSignIn() {
        if (isBusy) return
        hideError()
        setLoadingState(true, getString(R.string.auth_signing_in))

        lifecycleScope.launch {
            when (val result = appContainer.authManager.signInWithGoogle(this@LoginActivity)) {
                is GoogleSignInResult.Success -> {
                    routeAuthenticatedUser()
                }
                is GoogleSignInResult.Cancelled -> {
                    setLoadingState(false)
                }
                is GoogleSignInResult.Error -> {
                    setLoadingState(false)
                    showError(result.message)
                }
            }
        }
    }

    private fun routeAuthenticatedUser() {
        lifecycleScope.launch {
            when (val destination = appContainer.sessionManager.resolvePostAuthDestination()) {
                is PostAuthDestination.Home -> {
                    val intent = Intent(this@LoginActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
                is PostAuthDestination.CustomerRegistration -> {
                    val intent = Intent(this@LoginActivity, CustomerRegistrationActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
                is PostAuthDestination.Login -> {
                    setLoadingState(false)
                }
                is PostAuthDestination.Error -> {
                    setLoadingState(false)
                    showError(destination.message)
                }
            }
        }
    }

    private fun setLoadingState(loading: Boolean, otpButtonLabel: String? = null) {
        isBusy = loading
        binding.progressLogin.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnContinueOtp.isEnabled = !loading
        binding.btnGoogleSignIn.isEnabled = !loading
        binding.etMobileNumber.isEnabled = !loading
        binding.actvCountryCode.isEnabled = !loading
        binding.btnContinueOtp.text = if (loading && !otpButtonLabel.isNullOrBlank()) {
            otpButtonLabel
        } else {
            getString(R.string.auth_continue_otp)
        }
    }

    private fun showError(message: String) {
        binding.tvLoginError.text = message
        binding.cardLoginError.visibility = View.VISIBLE
    }

    private fun hideError() {
        binding.cardLoginError.visibility = View.GONE
    }

    private fun showTermsDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.auth_terms_link))
            .setMessage(
                "1. Account Security: Access to Heman Krishi Kendra is verified via Firebase Authentication (Mobile OTP or Google Sign-In). Never share your OTP with anyone.\n\n" +
                    "2. Cash on Delivery (COD) Only: Physical agricultural goods, seeds, fertilizers, tools, and crop supplies ordered in this app are payable strictly by Cash on Delivery. No online payments are collected.\n\n" +
                    "3. Pricing & GST Invoicing: Applicable GST rates, HSN codes, and CGST/SGST or IGST tax splits are calculated based on configured store and delivery state details.\n\n" +
                    "4. Customer Data Ownership: Your profile is stored securely in Cloud Firestore and accessible only to your authenticated account. You may update or permanently delete your account and personal data from Account > Account & Security."
            )
            .setPositiveButton("Understood", null)
            .show()
    }

    private data class CountryCodeOption(val dialCode: String, val label: String)

    companion object {
        fun createClearTaskIntent(context: Context): Intent {
            return Intent(context, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        }
    }
}
