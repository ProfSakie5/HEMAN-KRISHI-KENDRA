package com.example.ui.info

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.databinding.ActivityContactBinding
import com.example.ui.common.BaseThemedActivity
import com.example.ui.settings.BusinessConfigActivity
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class ContactActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityContactBinding
    private var configuredPhone: String = ""
    private var configuredEmail: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityContactBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnOpenConfigFromContact.setOnClickListener {
            startActivity(Intent(this, BusinessConfigActivity::class.java))
        }

        binding.btnDialStore.setOnClickListener {
            if (configuredPhone.isBlank()) {
                Snackbar.make(binding.root, "Store phone number is not yet configured.", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$configuredPhone"))
            startActivity(intent)
        }

        binding.btnEmailStore.setOnClickListener {
            if (configuredEmail.isBlank()) {
                Snackbar.make(binding.root, "Store email address is not yet configured.", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$configuredEmail")).apply {
                putExtra(Intent.EXTRA_SUBJECT, "Customer Inquiry - Heman Krishi Kendra")
            }
            startActivity(intent)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.businessConfigRepository.businessConfigFlow.collect { config ->
                    configuredPhone = config.contactPhone
                    configuredEmail = config.contactEmail

                    binding.tvContactLegalName.text = config.legalBusinessName
                    binding.tvContactGstin.text = if (config.isGstinConfigured) {
                        "GSTIN: ${config.gstin}"
                    } else {
                        "GSTIN: Not yet configured"
                    }

                    binding.cardUnconfiguredBanner.visibility =
                        if (!config.isContactConfigured) View.VISIBLE else View.GONE

                    binding.tvContactAddress.text = config.businessAddress.ifBlank {
                        "Not configured yet. Supply official store address in Store & GST Configuration."
                    }
                    binding.tvContactHours.text = config.supportHours.ifBlank {
                        "Not configured yet."
                    }

                    binding.btnDialStore.text = if (configuredPhone.isNotBlank()) "Call $configuredPhone" else "Call (Unconfigured)"
                    binding.btnEmailStore.text = if (configuredEmail.isNotBlank()) "Email Store" else "Email (Unconfigured)"
                }
            }
        }
    }
}
