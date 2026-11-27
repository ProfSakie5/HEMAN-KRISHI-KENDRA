package com.example.ui.catalog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.example.MainActivity
import com.example.data.model.ProductCategory
import com.example.data.model.ProductSortOption
import com.example.databinding.FragmentCatalogBinding
import com.example.ui.adapters.ProductAdapter
import com.example.ui.product.ProductDetailActivity
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class CatalogFragment : Fragment() {

    private var _binding: FragmentCatalogBinding? = null
    private val binding get() = _binding!!

    private val mainActivity: MainActivity
        get() = requireActivity() as MainActivity

    private lateinit var productAdapter: ProductAdapter
    private var suppressChipCallback = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCatalogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        productAdapter = ProductAdapter(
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
        binding.rvCatalogProducts.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvCatalogProducts.adapter = productAdapter

        setupCategoryChips()
        setupSearchAndFilters()
        observeCatalog()
    }

    private fun setupCategoryChips() {
        val group = binding.chipGroupCategories
        group.removeAllViews()

        val allChip = Chip(requireContext()).apply {
            id = View.generateViewId()
            text = "All"
            isCheckable = true
            tag = null
        }
        group.addView(allChip)

        ProductCategory.entries.forEach { category ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = category.shortName
                contentDescription = category.displayName
                isCheckable = true
                tag = category.id
            }
            group.addView(chip)
        }

        group.setOnCheckedStateChangeListener { chipGroup, checkedIds ->
            if (suppressChipCallback) return@setOnCheckedStateChangeListener
            val checkedId = checkedIds.firstOrNull()
            val checkedChip = checkedId?.let { chipGroup.findViewById<Chip>(it) }
            val categoryId = checkedChip?.tag as? String
            mainActivity.mainViewModel.setSelectedCategory(categoryId)
        }
    }

    private fun setupSearchAndFilters() {
        binding.etSearch.doAfterTextChanged { editable ->
            val text = editable?.toString().orEmpty()
            if (text != mainActivity.mainViewModel.filterState.value.query) {
                mainActivity.mainViewModel.setSearchQuery(text)
            }
        }

        binding.chipInStockOnly.setOnCheckedChangeListener { _, isChecked ->
            mainActivity.mainViewModel.setInStockOnly(isChecked)
        }

        binding.chipGstFilter.setOnClickListener {
            showGstFilterDialog()
        }

        binding.btnSort.setOnClickListener {
            showSortDialog()
        }

        val resetAction = View.OnClickListener {
            mainActivity.mainViewModel.resetFilters()
            binding.etSearch.setText("")
        }
        binding.btnClearFilters.setOnClickListener(resetAction)
        binding.btnEmptyReset.setOnClickListener(resetAction)
    }

    private fun showGstFilterDialog() {
        val labels = arrayOf("All GST Rates", "0% GST (Exempt)", "5% GST", "12% GST", "18% GST")
        val values = arrayOf<Double?>(null, 0.0, 5.0, 12.0, 18.0)
        val current = mainActivity.mainViewModel.filterState.value.gstRateFilter
        val checkedIdx = values.indexOfFirst { it == current }.coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Filter by GST Slab")
            .setSingleChoiceItems(labels, checkedIdx) { dialog, which ->
                mainActivity.mainViewModel.setGstRateFilter(values[which])
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSortDialog() {
        val options = ProductSortOption.entries
        val labels = options.map { it.displayName }.toTypedArray()
        val current = mainActivity.mainViewModel.filterState.value.sortOption
        val checkedIdx = options.indexOf(current).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Sort Products")
            .setSingleChoiceItems(labels, checkedIdx) { dialog, which ->
                mainActivity.mainViewModel.setSortOption(options[which])
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun observeCatalog() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainActivity.mainViewModel.filterState.collect { filter ->
                        syncFilterUi(filter)
                    }
                }
                launch {
                    mainActivity.mainViewModel.filteredProducts.collect { list ->
                        productAdapter.submitList(list)
                        binding.tvResultCount.text = "${list.size} product(s) shown"
                        binding.layoutCatalogEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                        binding.rvCatalogProducts.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
                    }
                }
            }
        }
    }

    private fun syncFilterUi(filter: com.example.ui.main.CatalogFilterState) {
        suppressChipCallback = true
        for (i in 0 until binding.chipGroupCategories.childCount) {
            val chip = binding.chipGroupCategories.getChildAt(i) as? Chip ?: continue
            val isMatch = (chip.tag as? String) == filter.selectedCategoryId
            if (chip.isChecked != isMatch) {
                chip.isChecked = isMatch
            }
        }
        suppressChipCallback = false

        if (binding.chipInStockOnly.isChecked != filter.inStockOnly) {
            binding.chipInStockOnly.isChecked = filter.inStockOnly
        }

        binding.chipGstFilter.text = filter.gstRateFilter?.let { "GST: ${it.toInt()}%" } ?: "GST Filter"
        binding.btnSort.text = filter.sortOption.displayName
        binding.btnClearFilters.visibility = if (filter.hasActiveFilters) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
