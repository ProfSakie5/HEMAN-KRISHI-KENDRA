package com.example.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.R
import com.example.data.firebase.OtpSendResult
import com.example.data.firebase.PostAuthDestination
import com.example.databinding.ActivityOtpVerificationBinding
import com.example.ui.common.BaseThemedActivity
import kotlinx.coroutines.launch

class OtpVerificationActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityOtpVerificationBinding
    private lateinit var otpBoxes: List<EditText>

    private var verificationId: String = ""
    private var phoneNumber: String = ""
    private var resendTimer: CountDownTimer? = null
    private var isVerifying: Boolean = false
    private var isUpdatingProgrammatically: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOtpVerificationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbarOtp)
        applyBottomSystemBarInsets(binding.scrollOtp)

        verificationId = savedInstanceState?.getString(KEY_VERIFICATION_ID)
            ?: intent.getStringExtra(EXTRA_VERIFICATION_ID).orEmpty()
        phoneNumber = savedInstanceState?.getString(KEY_PHONE_NUMBER)
            ?: intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()

        if (verificationId.isBlank() || phoneNumber.isBlank()) {
            finish()
            return
        }

        binding.toolbarOtp.setNavigationOnClickListener { finish() }
        binding.tvOtpSubtitle.text = getString(R.string.auth_otp_sent_to, phoneNumber)
        binding.btnChangeNumber.setOnClickListener { finish() }

        otpBoxes = listOf(
            binding.etOtp1,
            binding.etOtp2,
            binding.etOtp3,
            binding.etOtp4,
            binding.etOtp5,
            binding.etOtp6
        )
        setupOtpInputs()

        binding.btnVerifyOtp.setOnClickListener { submitOtp() }
        binding.btnResendOtp.setOnClickListener { resendOtp() }

        startResendCountdown()
        binding.etOtp1.requestFocus()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_VERIFICATION_ID, verificationId)
        outState.putString(KEY_PHONE_NUMBER, phoneNumber)
    }

    override fun onDestroy() {
        resendTimer?.cancel()
        resendTimer = null
        super.onDestroy()
    }

    private fun setupOtpInputs() {
        otpBoxes.forEachIndexed { index, editText ->
            editText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (isUpdatingProgrammatically) return
                    hideError()
                    val digits = s?.toString().orEmpty().filter { it.isDigit() }

                    // Support pasting full 6-digit OTP into the first box
                    if (index == 0 && digits.length > 1) {
                        isUpdatingProgrammatically = true
                        digits.take(6).forEachIndexed { i, ch ->
                            otpBoxes[i].setText(ch.toString())
                            otpBoxes[i].setSelection(1)
                        }
                        isUpdatingProgrammatically = false
                        val nextFocus = minOf(digits.length, 5)
                        otpBoxes[nextFocus].requestFocus()
                        if (digits.length >= 6) {
                            submitOtp()
                        }
                        return
                    }

                    if (digits.length == 1) {
                        if (index < otpBoxes.lastIndex) {
                            otpBoxes[index + 1].requestFocus()
                        } else if (collectOtpCode().length == 6) {
                            submitOtp()
                        }
                    }
                }
            })

            editText.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN) {
                    if (editText.text.isNullOrEmpty() && index > 0) {
                        otpBoxes[index - 1].apply {
                            text?.clear()
                            requestFocus()
                        }
                        return@setOnKeyListener true
                    }
                }
                false
            }
        }

        binding.etOtp6.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitOtp()
                true
            } else {
                false
            }
        }
    }

    private fun collectOtpCode(): String {
        return otpBoxes.joinToString(separator = "") { it.text?.toString().orEmpty().trim() }
    }

    private fun submitOtp() {
        if (isVerifying) return
        hideError()

        val code = collectOtpCode()
        if (code.length != 6 || !code.all { it.isDigit() }) {
            showError("Please enter all 6 digits of the verification code.")
            return
        }

        setLoadingState(true, getString(R.string.auth_otp_verifying))
        lifecycleScope.launch {
            val verifyResult = appContainer.authManager.verifyOtpCode(verificationId, code)
            if (verifyResult.isFailure) {
                setLoadingState(false)
                showError(verifyResult.exceptionOrNull()?.message ?: "OTP verification failed. Please retry.")
                return@launch
            }
            routeAuthenticatedUser()
        }
    }

    private fun resendOtp() {
        if (isVerifying) return
        hideError()
        setLoadingState(true, getString(R.string.auth_sending_otp))

        appContainer.authManager.sendOtp(
            activity = this,
            e164PhoneNumber = phoneNumber,
            forceResend = true
        ) { result ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                when (result) {
                    is OtpSendResult.CodeSent -> {
                        verificationId = result.verificationId
                        clearOtpBoxes()
                        setLoadingState(false)
                        startResendCountdown()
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

    private fun routeAuthenticatedUser() {
        lifecycleScope.launch {
            when (val destination = appContainer.sessionManager.resolvePostAuthDestination()) {
                is PostAuthDestination.Home -> {
                    val intent = Intent(this@OtpVerificationActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
                is PostAuthDestination.CustomerRegistration -> {
                    val intent = Intent(
                        this@OtpVerificationActivity,
                        CustomerRegistrationActivity::class.java
                    ).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
                is PostAuthDestination.Login -> {
                    startActivity(LoginActivity.createClearTaskIntent(this@OtpVerificationActivity))
                    finish()
                }
                is PostAuthDestination.Error -> {
                    setLoadingState(false)
                    showError(destination.message)
                }
            }
        }
    }

    private fun startResendCountdown() {
        resendTimer?.cancel()
        binding.btnResendOtp.visibility = View.GONE
        binding.btnResendOtp.isEnabled = false
        binding.tvResendCountdown.visibility = View.VISIBLE

        resendTimer = object : CountDownTimer(RESEND_COOLDOWN_MS, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = ((millisUntilFinished + 999L) / 1000L).toInt()
                binding.tvResendCountdown.text = getString(R.string.auth_otp_resend_in, seconds)
            }

            override fun onFinish() {
                binding.tvResendCountdown.visibility = View.GONE
                binding.btnResendOtp.visibility = View.VISIBLE
                binding.btnResendOtp.isEnabled = true
            }
        }.start()
    }

    private fun clearOtpBoxes() {
        isUpdatingProgrammatically = true
        otpBoxes.forEach { it.text?.clear() }
        isUpdatingProgrammatically = false
        otpBoxes.first().requestFocus()
    }

    private fun setLoadingState(loading: Boolean, label: String? = null) {
        isVerifying = loading
        binding.progressOtp.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnVerifyOtp.isEnabled = !loading
        binding.btnChangeNumber.isEnabled = !loading
        otpBoxes.forEach { it.isEnabled = !loading }
        binding.btnVerifyOtp.text = if (loading && !label.isNullOrBlank()) {
            label
        } else {
            getString(R.string.auth_otp_verify_btn)
        }
    }

    private fun showError(message: String) {
        binding.tvOtpError.text = message
        binding.cardOtpError.visibility = View.VISIBLE
    }

    private fun hideError() {
        binding.cardOtpError.visibility = View.GONE
    }

    companion object {
        private const val EXTRA_VERIFICATION_ID = "extra_verification_id"
        private const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        private const val KEY_VERIFICATION_ID = "key_verification_id"
        private const val KEY_PHONE_NUMBER = "key_phone_number"
        private const val RESEND_COOLDOWN_MS = 60_000L

        fun createIntent(context: Context, verificationId: String, phoneNumber: String): Intent {
            return Intent(context, OtpVerificationActivity::class.java).apply {
                putExtra(EXTRA_VERIFICATION_ID, verificationId)
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
            }
        }
    }
}
