package com.example.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.HemanKrishiApplication
import com.example.MainActivity
import com.example.data.model.ProductCategory
import com.example.databinding.FragmentHomeBinding
import com.example.ui.adapters.CategoryAdapter
import com.example.ui.adapters.ProductAdapter
import com.example.ui.product.ProductDetailActivity
import com.example.ui.settings.BusinessConfigActivity
import com.example.ui.wishlist.WishlistActivity
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val mainActivity: MainActivity
        get() = requireActivity() as MainActivity

    private val homeInventoryViewModel: HomeInventoryViewModel by viewModels {
        val app = requireActivity().application as HemanKrishiApplication
        HomeInventoryViewModel.Factory(
            inventoryRepository = app.productInventoryRepository,
            commerceRepository = app.commerceRepository
        )
    }

    private lateinit var inventoryAdapter: ProductAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvCategories.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategories.adapter = CategoryAdapter(ProductCategory.entries) { category ->
            homeInventoryViewModel.selectCategoryFilter(category.id)
        }

        inventoryAdapter = ProductAdapter(
            onProductClick = { product ->
                startActivity(ProductDetailActivity.createIntent(requireContext(), product.id))
            },
            onAddToCartClick = { product ->
                mainActivity.mainViewModel.addToCart(product.id, 1)
            },
            onWishlistToggle = { product ->
                mainActivity.mainViewModel.toggleWishlist(product.id)
            }
        )
        binding.rvFeaturedProducts.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvFeaturedProducts.adapter = inventoryAdapter

        binding.chipInventoryAll.setOnClickListener {
            homeInventoryViewModel.setShowFeaturedOnly(false)
        }
        binding.chipInventoryFeatured.setOnClickListener {
            homeInventoryViewModel.setShowFeaturedOnly(true)
        }
        binding.chipActiveCategoryFilter.setOnCloseIconClickListener {
            homeInventoryViewModel.selectCategoryFilter(null)
        }

        binding.cardQuickSearch.setOnClickListener {
            mainActivity.navigateToCatalog(categoryId = null, focusSearch = true)
        }
        binding.btnHeroExplore.setOnClickListener {
            mainActivity.navigateToCatalog(categoryId = null)
        }
        binding.btnSeeAllCategories.setOnClickListener {
            mainActivity.navigateToCatalog(categoryId = null)
        }
        binding.btnSeeAllFeatured.setOnClickListener {
            mainActivity.navigateToCatalog(categoryId = homeInventoryViewModel.selectedCategoryId.value)
        }
        binding.btnHomeWishlist.setOnClickListener {
            startActivity(Intent(requireContext(), WishlistActivity::class.java))
        }
        binding.btnConfigureStoreFromBanner.setOnClickListener {
            startActivity(Intent(requireContext(), BusinessConfigActivity::class.java))
        }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainActivity.mainViewModel.businessConfig.collect { config ->
                        binding.tvStoreTitle.text = config.tradeName.ifBlank { "Heman Krishi Kendra" }
                        binding.cardDemoNotice.visibility =
                            if (config.isDemoCatalogActive || !config.isGstinConfigured) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    homeInventoryViewModel.inventoryUiState.collect { state ->
                        when (state) {
                            is HomeInventoryUiState.Loading -> {
                                binding.progressHome.visibility = View.VISIBLE
                                binding.tvHomeInventoryMessage.visibility = View.GONE
                                binding.tvInventoryStats.text = "Loading agricultural product inventory…"
                            }
                            is HomeInventoryUiState.Success -> {
                                binding.progressHome.visibility = View.GONE
                                binding.tvHomeInventoryMessage.visibility = View.GONE
                                binding.rvFeaturedProducts.visibility = View.VISIBLE

                                val lowStockNote = if (state.lowStockCount > 0) {
                                    " • ${state.lowStockCount} low stock"
                                } else {
                                    ""
                                }
                                binding.tvInventoryStats.text =
                                    "Showing ${state.products.size} of ${state.totalInventoryCount} items • ${state.inStockCount} in stock$lowStockNote"

                                updateCategoryChip(state.selectedCategoryId)
                                inventoryAdapter.submitList(state.products) {
                                    _binding?.rvFeaturedProducts?.requestLayout()
                                }
                            }
                            is HomeInventoryUiState.Empty -> {
                                binding.progressHome.visibility = View.GONE
                                binding.rvFeaturedProducts.visibility = View.GONE
                                binding.tvHomeInventoryMessage.visibility = View.VISIBLE
                                binding.tvHomeInventoryMessage.text =
                                    "No products match the selected filter. Tap the filter chip to reset."
                                updateCategoryChip(state.selectedCategoryId)
                            }
                            is HomeInventoryUiState.Error -> {
                                binding.progressHome.visibility = View.GONE
                                binding.rvFeaturedProducts.visibility = View.GONE
                                binding.tvHomeInventoryMessage.visibility = View.VISIBLE
                                binding.tvHomeInventoryMessage.text = state.message
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateCategoryChip(categoryId: String?) {
        if (categoryId == null) {
            binding.chipActiveCategoryFilter.visibility = View.GONE
        } else {
            binding.chipActiveCategoryFilter.visibility = View.VISIBLE
            binding.chipActiveCategoryFilter.text = ProductCategory.fromId(categoryId).displayName
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
