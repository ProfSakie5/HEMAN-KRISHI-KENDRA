package com.example.ui.settings

import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.lifecycle.lifecycleScope
import com.example.data.model.BusinessConfig
import com.example.data.model.IndianGstState
import com.example.data.model.IndianStates
import com.example.data.model.InvoiceTaxPoint
import com.example.databinding.ActivityBusinessConfigBinding
import com.example.domain.validation.InputValidator
import com.example.ui.common.BaseThemedActivity
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class BusinessConfigActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityBusinessConfigBinding
    private var selectedState: IndianGstState? = null
    private var selectedTaxPoint: InvoiceTaxPoint = InvoiceTaxPoint.ON_ORDER_CONFIRMATION

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBusinessConfigBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val states = IndianStates.ALL
        binding.actvBusinessState.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, states.map { it.displayLabel() })
        )
        binding.actvBusinessState.setOnItemClickListener { _, _, position, _ ->
            selectedState = states[position]
        }

        val taxPoints = InvoiceTaxPoint.entries
        binding.actvTaxPoint.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, taxPoints.map { it.displayName })
        )
        binding.actvTaxPoint.setOnItemClickListener { _, _, position, _ ->
            selectedTaxPoint = taxPoints[position]
        }

        lifecycleScope.launch {
            val current = appContainer.businessConfigRepository.getBusinessConfig()
            populateForm(current)
        }

        binding.btnSaveBusinessConfig.setOnClickListener { saveConfiguration() }
    }

    private fun populateForm(config: BusinessConfig) {
        binding.etLegalName.setText(config.legalBusinessName)
        binding.etTradeName.setText(config.tradeName)
        binding.etBusinessGstin.setText(config.gstin)
        binding.etBusinessAddress.setText(config.businessAddress)
        binding.etContactPhone.setText(config.contactPhone)
        binding.etContactEmail.setText(config.contactEmail)
        binding.etSupportHours.setText(config.supportHours)
        binding.etShippingCharge.setText(
            if (config.shippingChargeInr > 0.0) config.shippingChargeInr.toString() else "0"
        )
        binding.etFreeShippingThreshold.setText(
            if (config.freeShippingThresholdInr > 0.0) config.freeShippingThresholdInr.toString() else "0"
        )
        binding.etInvoicePrefix.setText(config.invoicePrefix)

        selectedState = IndianStates.findByCode(config.businessStateCode)
        selectedState?.let { binding.actvBusinessState.setText(it.displayLabel(), false) }

        selectedTaxPoint = config.invoiceTaxPoint
        binding.actvTaxPoint.setText(selectedTaxPoint.displayName, false)
        binding.switchDemoCatalog.isChecked = config.isDemoCatalogActive
    }

    private fun saveConfiguration() {
        val shipping = binding.etShippingCharge.text?.toString()?.toDoubleOrNull() ?: 0.0
        val threshold = binding.etFreeShippingThreshold.text?.toString()?.toDoubleOrNull() ?: 0.0

        val updated = BusinessConfig(
            legalBusinessName = binding.etLegalName.text?.toString().orEmpty().trim(),
            tradeName = binding.etTradeName.text?.toString().orEmpty().trim().ifBlank { "Heman Krishi Kendra" },
            gstin = binding.etBusinessGstin.text?.toString().orEmpty().trim().uppercase(),
            businessStateName = selectedState?.name.orEmpty(),
            businessStateCode = selectedState?.code.orEmpty(),
            businessAddress = binding.etBusinessAddress.text?.toString().orEmpty().trim(),
            contactPhone = binding.etContactPhone.text?.toString().orEmpty().trim(),
            contactEmail = binding.etContactEmail.text?.toString().orEmpty().trim(),
            supportHours = binding.etSupportHours.text?.toString().orEmpty().trim(),
            shippingChargeInr = shipping,
            freeShippingThresholdInr = threshold,
            invoicePrefix = binding.etInvoicePrefix.text?.toString().orEmpty().trim().ifBlank { "HKK-INV" },
            invoiceTaxPoint = selectedTaxPoint,
            isDemoCatalogActive = binding.switchDemoCatalog.isChecked
        )

        val validation = InputValidator.validateBusinessConfig(updated)
        if (!validation.isValid) {
            Snackbar.make(binding.root, validation.errorMessage ?: "Invalid configuration", Snackbar.LENGTH_LONG).show()
            return
        }

        lifecycleScope.launch {
            appContainer.businessConfigRepository.saveBusinessConfig(updated)
            Snackbar.make(binding.root, "Store & GST configuration saved.", Snackbar.LENGTH_SHORT).show()
            finish()
        }
    }
}
