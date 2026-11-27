package com.example.ui.cart

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.MainActivity
import com.example.databinding.FragmentCartBinding
import com.example.ui.adapters.CartAdapter
import com.example.ui.checkout.CheckoutActivity
import com.example.ui.common.Formatters
import com.example.ui.product.ProductDetailActivity
import kotlinx.coroutines.launch

class CartFragment : Fragment() {

    private var _binding: FragmentCartBinding? = null
    private val binding get() = _binding!!

    private val mainActivity: MainActivity
        get() = requireActivity() as MainActivity

    private lateinit var cartAdapter: CartAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cartAdapter = CartAdapter(
            onQuantityChanged = { productId, newQty ->
                mainActivity.mainViewModel.updateCartQuantity(productId, newQty)
            },
            onRemoveClicked = { productId ->
                mainActivity.mainViewModel.removeFromCart(productId)
            },
            onItemClicked = { productId ->
                startActivity(ProductDetailActivity.createIntent(requireContext(), productId))
            }
        )
        binding.rvCartItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCartItems.adapter = cartAdapter

        binding.btnCartExplore.setOnClickListener {
            mainActivity.navigateToCatalog(null)
        }
        binding.btnProceedCheckout.setOnClickListener {
            startActivity(Intent(requireContext(), CheckoutActivity::class.java))
        }

        observeCart()
    }

    private fun observeCart() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.mainViewModel.cartUiSummary.collect { state ->
                    val isEmpty = state.items.isEmpty()
                    binding.layoutCartEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
                    binding.scrollCartContent.visibility = if (isEmpty) View.GONE else View.VISIBLE
                    binding.cardCartBottomBar.visibility = if (isEmpty) View.GONE else View.VISIBLE

                    cartAdapter.submitList(state.items) {
                        _binding?.rvCartItems?.requestLayout()
                    }
                    val s = state.taxSummary
                    binding.tvCartSubtotal.text = Formatters.formatInr(s.subtotalExclTax)
                    binding.tvCartTaxLabel.text = if (s.isIntraState) {
                        "Applicable GST (CGST + SGST)"
                    } else {
                        "Applicable GST (IGST)"
                    }
                    binding.tvCartTaxAmount.text = Formatters.formatInr(s.totalTax)
                    binding.tvCartShipping.text = if (s.shippingCharge > 0.0) {
                        Formatters.formatInr(s.shippingCharge)
                    } else {
                        "₹0.00 (Free / Not Configured)"
                    }
                    binding.tvCartGrandTotal.text = Formatters.formatInr(s.grandTotal)
                    binding.tvBottomBarTotal.text = Formatters.formatInr(s.grandTotal)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
