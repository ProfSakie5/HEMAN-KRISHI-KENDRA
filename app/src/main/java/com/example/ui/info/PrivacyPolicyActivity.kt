package com.example.ui.info

import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.databinding.ActivityPrivacyPolicyBinding
import com.example.ui.common.BaseThemedActivity
import kotlinx.coroutines.launch

class PrivacyPolicyActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityPrivacyPolicyBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPrivacyPolicyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.businessConfigRepository.businessConfigFlow.collect { config ->
                    val contactEmail = config.contactEmail.ifBlank { "[Configure Official Privacy Contact Email]" }
                    val contactPhone = config.contactPhone.ifBlank { "[Configure Official Contact Phone]" }
                    val legalName = config.legalBusinessName

                    binding.tvPrivacyPolicyBody.text = buildString {
                        appendLine("PRIVACY POLICY & DATA SAFETY DISCLOSURE")
                        appendLine("Entity: $legalName")
                        appendLine("Template Status: ${config.privacyPolicyVersion}")
                        appendLine("Note: Replace and have this policy reviewed by legal counsel before Google Play production launch.")
                        appendLine()
                        appendLine("1. Information Stored by This App")
                        appendLine("When you browse and place Cash on Delivery (COD) orders, the app records only the customer information you provide: full name, mobile number, optional email, delivery address, state code for GST calculation, optional buyer GSTIN, cart items, wishlist items, and order/invoice history.")
                        appendLine()
                        appendLine("2. Payment & Financial Privacy")
                        appendLine("Cash on Delivery (COD) is the sole payment method. This app does not collect, store, or process UPI IDs, bank accounts, credit/debit card numbers, or third-party wallet credentials.")
                        appendLine()
                        appendLine("3. Local Device Storage & Security Transparency")
                        appendLine("In its current local-only configuration, all customer profile, address, cart, and order data is stored locally on your Android device in app-private Room (SQLite) and Jetpack DataStore files. Storing data locally does NOT automatically guarantee encryption against physical device compromise or provide cross-device cloud backup. Protect your device with a screen lock.")
                        appendLine()
                        appendLine("4. Permissions & Third-Party Sharing")
                        appendLine("This app does not request camera, location, contacts, microphone, or broad external storage permissions. Generated GST PDF invoices are written to app-private storage and printed or shared only when you explicitly tap Print or Share. No third-party advertising SDKs or hidden analytics trackers are included.")
                        appendLine()
                        appendLine("5. Data Deletion & User Control")
                        appendLine("You may edit or delete saved delivery addresses directly inside the app, or clear all local app data via Android Settings > Apps > Heman Krishi Kendra > Storage > Clear Storage.")
                        appendLine()
                        appendLine("6. Privacy Contact")
                        appendLine("Email: $contactEmail")
                        append("Phone: $contactPhone")
                    }
                }
            }
        }
    }
}
