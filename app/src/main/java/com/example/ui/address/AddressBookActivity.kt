package com.example.ui.address

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.local.entity.DeliveryAddressEntity
import com.example.data.model.IndianStates
import com.example.databinding.ActivityAddressBookBinding
import com.example.databinding.DialogAddressFormBinding
import com.example.domain.validation.InputValidator
import com.example.ui.adapters.AddressAdapter
import com.example.ui.common.BaseThemedActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AddressBookActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityAddressBookBinding
    private lateinit var adapter: AddressAdapter
    private var isSelectionMode: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddressBookBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isSelectionMode = intent.getBooleanExtra(EXTRA_SELECTION_MODE, false)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.fabAddAddress)
        binding.toolbar.setNavigationOnClickListener { finish() }
        if (isSelectionMode) {
            binding.toolbar.title = "Select Delivery Address"
        }

        adapter = AddressAdapter(
            isSelectionMode = isSelectionMode,
            onSelect = { address ->
                setResult(
                    Activity.RESULT_OK,
                    Intent().putExtra(RESULT_ADDRESS_ID, address.id)
                )
                finish()
            },
            onSetDefault = { address ->
                lifecycleScope.launch {
                    appContainer.commerceRepository.setDefaultAddress(address.id)
                }
            },
            onEdit = { address -> showAddressFormDialog(address) },
            onDelete = { address -> confirmDeleteAddress(address) }
        )

        binding.rvAddresses.layoutManager = LinearLayoutManager(this)
        binding.rvAddresses.adapter = adapter
        binding.fabAddAddress.setOnClickListener { showAddressFormDialog(null) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.commerceRepository.observeAddresses().collect { list ->
                    adapter.submitList(list)
                    binding.layoutAddressesEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    binding.rvAddresses.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
                }
            }
        }
    }

    private fun confirmDeleteAddress(address: DeliveryAddressEntity) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Address?")
            .setMessage("Remove ${address.label.ifBlank { address.recipientName }} from saved addresses?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                lifecycleScope.launch {
                    appContainer.commerceRepository.deleteAddress(address.id)
                }
            }
            .show()
    }

    private fun showAddressFormDialog(existing: DeliveryAddressEntity?) {
        val formBinding = DialogAddressFormBinding.inflate(layoutInflater)
        val states = IndianStates.ALL
        val stateLabels = states.map { it.displayLabel() }
        formBinding.actvAddrState.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, stateLabels)
        )

        var selectedState = existing?.stateCode?.let { IndianStates.findByCode(it) }
        existing?.let { addr ->
            formBinding.etAddrLabel.setText(addr.label)
            formBinding.etAddrName.setText(addr.recipientName)
            formBinding.etAddrPhone.setText(addr.phoneNumber)
            formBinding.etAddrLine1.setText(addr.line1)
            formBinding.etAddrLine2.setText(addr.line2)
            formBinding.etAddrCity.setText(addr.villageOrCity)
            formBinding.etAddrDistrict.setText(addr.district)
            formBinding.etAddrPincode.setText(addr.pincode)
            formBinding.etAddrLandmark.setText(addr.landmark)
            formBinding.cbDefaultAddress.isChecked = addr.isDefault
            selectedState?.let { formBinding.actvAddrState.setText(it.displayLabel(), false) }
        }

        formBinding.actvAddrState.setOnItemClickListener { _, _, position, _ ->
            selectedState = states[position]
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "Add Delivery Address" else "Edit Delivery Address")
            .setView(formBinding.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val label = formBinding.etAddrLabel.text?.toString().orEmpty().trim().ifBlank { "Delivery Address" }
                val recipient = formBinding.etAddrName.text?.toString().orEmpty()
                val phone = formBinding.etAddrPhone.text?.toString().orEmpty()
                val line1 = formBinding.etAddrLine1.text?.toString().orEmpty()
                val line2 = formBinding.etAddrLine2.text?.toString().orEmpty()
                val city = formBinding.etAddrCity.text?.toString().orEmpty()
                val district = formBinding.etAddrDistrict.text?.toString().orEmpty()
                val pincode = formBinding.etAddrPincode.text?.toString().orEmpty()
                val landmark = formBinding.etAddrLandmark.text?.toString().orEmpty()
                val state = selectedState

                val validation = InputValidator.validateAddressFields(
                    recipientName = recipient,
                    phone = phone,
                    line1 = line1,
                    villageOrCity = city,
                    stateCode = state?.code.orEmpty(),
                    pincode = pincode
                )
                if (!validation.isValid) {
                    Toast.makeText(this, validation.errorMessage, Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }

                val entity = DeliveryAddressEntity(
                    id = existing?.id ?: 0L,
                    label = label,
                    recipientName = recipient.trim(),
                    phoneNumber = phone.trim(),
                    line1 = line1.trim(),
                    line2 = line2.trim(),
                    villageOrCity = city.trim(),
                    district = district.trim(),
                    stateName = state!!.name,
                    stateCode = state.code,
                    pincode = pincode.trim(),
                    landmark = landmark.trim(),
                    isDefault = formBinding.cbDefaultAddress.isChecked
                )

                lifecycleScope.launch {
                    val savedId = appContainer.commerceRepository.saveAddress(entity)
                    dialog.dismiss()
                    if (isSelectionMode) {
                        setResult(Activity.RESULT_OK, Intent().putExtra(RESULT_ADDRESS_ID, savedId))
                        finish()
                    }
                }
            }
        }
        dialog.show()
    }

    companion object {
        private const val EXTRA_SELECTION_MODE = "extra_selection_mode"
        const val RESULT_ADDRESS_ID = "result_address_id"

        fun createSelectionIntent(context: Context): Intent =
            Intent(context, AddressBookActivity::class.java).putExtra(EXTRA_SELECTION_MODE, true)
    }
}
