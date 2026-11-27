package com.example.ui.account

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.HemanKrishiApplication
import com.example.MainActivity
import com.example.data.firebase.AccountDeleteResult
import com.example.data.firebase.CustomerProfile
import com.example.data.firebase.FirestoreErrorHandler
import com.example.data.local.entity.CustomerProfileEntity
import com.example.data.model.IndianStates
import com.example.databinding.DialogProfileFormBinding
import com.example.databinding.FragmentAccountBinding
import com.example.domain.validation.InputValidator
import com.example.ui.address.AddressBookActivity
import com.example.ui.auth.LoginActivity
import com.example.ui.info.ContactActivity
import com.example.ui.info.PrivacyPolicyActivity
import com.example.ui.orders.OrdersActivity
import com.example.ui.settings.BusinessConfigActivity
import com.example.ui.settings.ThemeSettingsActivity
import com.example.ui.wishlist.WishlistActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AccountFragment : Fragment() {

    private var _binding: FragmentAccountBinding? = null
    private val binding get() = _binding!!

    private val mainActivity: MainActivity
        get() = requireActivity() as MainActivity

    private val appContainer: HemanKrishiApplication
        get() = requireActivity().application as HemanKrishiApplication

    private var latestLocalProfile: CustomerProfileEntity? = null
    private var latestCloudProfile: CustomerProfile? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAccountBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnEditProfile.setOnClickListener { showEditProfileDialog() }
        binding.rowOrders.setOnClickListener {
            startActivity(Intent(requireContext(), OrdersActivity::class.java))
        }
        binding.rowWishlist.setOnClickListener {
            startActivity(Intent(requireContext(), WishlistActivity::class.java))
        }
        binding.rowAddresses.setOnClickListener {
            startActivity(Intent(requireContext(), AddressBookActivity::class.java))
        }
        binding.rowThemeSettings.setOnClickListener {
            startActivity(Intent(requireContext(), ThemeSettingsActivity::class.java))
        }
        binding.rowContact.setOnClickListener {
            startActivity(Intent(requireContext(), ContactActivity::class.java))
        }
        binding.rowPrivacy.setOnClickListener {
            startActivity(Intent(requireContext(), PrivacyPolicyActivity::class.java))
        }
        binding.rowBusinessConfig.setOnClickListener {
            startActivity(Intent(requireContext(), BusinessConfigActivity::class.java))
        }
        binding.rowLogout.setOnClickListener { confirmLogout() }
        binding.rowDeleteAccount.setOnClickListener { confirmDeleteAccount() }

        observeProfile()
        loadCloudProfileSnapshot()
    }

    private fun loadCloudProfileSnapshot() {
        val uid = appContainer.sessionManager.currentUserId ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val result = appContainer.firebaseRepository.getCustomerProfile(uid)
            result.getOrNull()?.let { cloud ->
                latestCloudProfile = cloud
                renderProfileHeader()
            }
        }
    }

    private fun observeProfile() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.mainViewModel.customerProfile.collect { profile ->
                    latestLocalProfile = profile
                    renderProfileHeader()
                }
            }
        }
    }

    private fun renderProfileHeader() {
        val cloud = latestCloudProfile
        val local = latestLocalProfile
        val authUser = appContainer.sessionManager.currentUser

        val name = cloud?.fullName?.takeIf { it.isNotBlank() }
            ?: local?.fullName?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Verified Customer"

        val phone = cloud?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: local?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: authUser?.phoneNumber?.takeIf { it.isNotBlank() }

        val email = cloud?.email?.takeIf { it.isNotBlank() }
            ?: local?.email?.takeIf { it.isNotBlank() }
            ?: authUser?.email?.takeIf { it.isNotBlank() }

        val location = listOfNotNull(
            cloud?.city?.takeIf { it.isNotBlank() },
            cloud?.state?.takeIf { it.isNotBlank() } ?: local?.stateName?.takeIf { it.isNotBlank() },
            cloud?.pinCode?.takeIf { it.isNotBlank() }
        ).joinToString(", ").takeIf { it.isNotBlank() }

        binding.tvProfileName.text = name
        val summary = listOfNotNull(phone, email, location).joinToString(" • ")
        binding.tvProfileSub.text = summary.ifBlank {
            "Signed in with Firebase Authentication. Tap Edit Profile to update details."
        }
    }

    private fun showEditProfileDialog() {
        val dialogBinding = DialogProfileFormBinding.inflate(layoutInflater)
        val states = IndianStates.ALL
        val stateLabels = states.map { it.displayLabel() }
        dialogBinding.actvProfileState.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, stateLabels)
        )

        var selectedState = latestLocalProfile?.stateCode?.let { IndianStates.findByCode(it) }
            ?: latestCloudProfile?.state?.let { name ->
                IndianStates.ALL.firstOrNull { it.name.equals(name, ignoreCase = true) }
            }

        dialogBinding.etProfileName.setText(latestCloudProfile?.fullName ?: latestLocalProfile?.fullName.orEmpty())
        dialogBinding.etProfilePhone.setText(latestCloudProfile?.phoneNumber ?: latestLocalProfile?.phoneNumber.orEmpty())
        dialogBinding.etProfileEmail.setText(latestCloudProfile?.email ?: latestLocalProfile?.email.orEmpty())
        dialogBinding.etProfileGstin.setText(latestLocalProfile?.buyerGstin.orEmpty())
        selectedState?.let { dialogBinding.actvProfileState.setText(it.displayLabel(), false) }

        dialogBinding.actvProfileState.setOnItemClickListener { _, _, position, _ ->
            selectedState = states[position]
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Edit Customer Profile")
            .setView(dialogBinding.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = dialogBinding.etProfileName.text?.toString().orEmpty()
                val phone = dialogBinding.etProfilePhone.text?.toString().orEmpty()
                val email = dialogBinding.etProfileEmail.text?.toString().orEmpty()
                val gstin = dialogBinding.etProfileGstin.text?.toString().orEmpty().trim().uppercase()

                val nameCheck = InputValidator.validateName(name, "Full name")
                if (!nameCheck.isValid) {
                    Toast.makeText(requireContext(), nameCheck.errorMessage, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val phoneCheck = InputValidator.validateIndianPhone(phone)
                if (!phoneCheck.isValid) {
                    Toast.makeText(requireContext(), phoneCheck.errorMessage, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val emailCheck = InputValidator.validateOptionalEmail(email)
                if (!emailCheck.isValid) {
                    Toast.makeText(requireContext(), emailCheck.errorMessage, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val gstinCheck = InputValidator.validateOptionalGstin(gstin)
                if (!gstinCheck.isValid) {
                    Toast.makeText(requireContext(), gstinCheck.errorMessage, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val stateName = selectedState?.name ?: latestCloudProfile?.state.orEmpty().ifBlank { "Maharashtra" }
                val address = latestCloudProfile?.deliveryAddress.orEmpty().ifBlank { "Primary Delivery Address" }
                val city = latestCloudProfile?.city.orEmpty().ifBlank { "Local City" }
                val pinCode = latestCloudProfile?.pinCode.orEmpty().ifBlank { "400001" }

                viewLifecycleOwner.lifecycleScope.launch {
                    val updateResult = appContainer.sessionManager.updateCustomerProfileEverywhere(
                        fullName = name,
                        phoneNumber = phone,
                        email = email,
                        deliveryAddress = address,
                        city = city,
                        state = stateName,
                        pinCode = pinCode,
                        buyerGstin = gstin
                    )
                    if (updateResult.isSuccess) {
                        loadCloudProfileSnapshot()
                        Toast.makeText(requireContext(), "Profile updated in Cloud & device.", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    } else {
                        val err = updateResult.exceptionOrNull()
                        val msg = if (err != null) FirestoreErrorHandler.toUserFriendlyMessage(err)
                        else "Unable to save profile."
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Log Out?")
            .setMessage("You will be signed out of Heman Krishi Kendra on this device. Your customer profile remains safely stored in your account.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Log Out") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val ctx = requireContext()
                    appContainer.sessionManager.logout(ctx)
                    startActivity(LoginActivity.createClearTaskIntent(ctx))
                    requireActivity().finish()
                }
            }
            .show()
    }

    private fun confirmDeleteAccount() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete Account & Data?")
            .setMessage(
                "This permanently deletes:\n" +
                    "• Your Cloud Firestore customer profile\n" +
                    "• Your saved cart, wishlist, delivery addresses, and local order history on this device\n" +
                    "• Your Firebase Authentication account\n\n" +
                    "This action cannot be undone."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete Permanently") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val ctx = requireContext()
                    when (val result = appContainer.sessionManager.deleteAccountAndData(ctx)) {
                        is AccountDeleteResult.Deleted -> {
                            Toast.makeText(ctx, "Account and customer data permanently deleted.", Toast.LENGTH_LONG).show()
                            startActivity(LoginActivity.createClearTaskIntent(ctx))
                            requireActivity().finish()
                        }
                        is AccountDeleteResult.RequiresRecentLogin -> {
                            MaterialAlertDialogBuilder(ctx)
                                .setTitle("Re-authentication Required")
                                .setMessage(result.message)
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Log Out to Re-Verify") { _, _ ->
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        appContainer.sessionManager.logout(ctx)
                                        startActivity(LoginActivity.createClearTaskIntent(ctx))
                                        requireActivity().finish()
                                    }
                                }
                                .show()
                        }
                        is AccountDeleteResult.Error -> {
                            Toast.makeText(ctx, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
