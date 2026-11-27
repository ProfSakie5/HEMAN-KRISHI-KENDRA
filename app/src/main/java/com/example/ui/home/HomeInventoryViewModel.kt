package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CommerceRepository
import com.example.data.repository.ProductInventoryRepository
import com.example.ui.adapters.ProductUiItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeInventoryUiState {
    data object Loading : HomeInventoryUiState
    data class Success(
        val products: List<ProductUiItem>,
        val totalInventoryCount: Int,
        val inStockCount: Int,
        val lowStockCount: Int,
        val selectedCategoryId: String?,
        val showFeaturedOnly: Boolean
    ) : HomeInventoryUiState

    data class Empty(val selectedCategoryId: String?) : HomeInventoryUiState
    data class Error(val message: String) : HomeInventoryUiState
}

/**
 * Home screen ViewModel fetching agricultural product inventory from Room via
 * [ProductInventoryRepository] and exposing reactive UI state for the Home RecyclerView.
 */
class HomeInventoryViewModel(
    private val inventoryRepository: ProductInventoryRepository,
    private val commerceRepository: CommerceRepository
) : ViewModel() {

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _showFeaturedOnly = MutableStateFlow(false)
    val showFeaturedOnly: StateFlow<Boolean> = _showFeaturedOnly.asStateFlow()

    init {
        viewModelScope.launch {
            inventoryRepository.ensureInitialInventorySeeded()
        }
    }

    val inventoryUiState: StateFlow<HomeInventoryUiState> = combine(
        inventoryRepository.allProducts,
        commerceRepository.observeWishlistIds(),
        _selectedCategoryId,
        _showFeaturedOnly
    ) { allProducts, wishlistIds, selectedCategory, featuredOnly ->
        val wishSet = wishlistIds.toSet()
        val totalCount = allProducts.size
        val inStockCount = allProducts.count { it.stockQuantity > 0 }
        val lowStockCount = allProducts.count { it.stockQuantity in 1..5 }

        val filtered = allProducts.filter { product ->
            val matchesCategory = selectedCategory == null || product.categoryId == selectedCategory
            val matchesFeatured = !featuredOnly || product.isFeatured
            matchesCategory && matchesFeatured
        }

        if (filtered.isEmpty() && allProducts.isNotEmpty()) {
            HomeInventoryUiState.Empty(selectedCategory)
        } else if (allProducts.isEmpty()) {
            HomeInventoryUiState.Loading
        } else {
            HomeInventoryUiState.Success(
                products = filtered.map { ProductUiItem(it, wishSet.contains(it.id)) },
                totalInventoryCount = totalCount,
                inStockCount = inStockCount,
                lowStockCount = lowStockCount,
                selectedCategoryId = selectedCategory,
                showFeaturedOnly = featuredOnly
            )
        }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(HomeInventoryUiState.Error(error.localizedMessage ?: "Failed to load agricultural inventory."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeInventoryUiState.Loading
    )

    fun selectCategoryFilter(categoryId: String?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun setShowFeaturedOnly(featuredOnly: Boolean) {
        _showFeaturedOnly.value = featuredOnly
    }

    fun clearFilters() {
        _selectedCategoryId.value = null
        _showFeaturedOnly.value = false
    }

    class Factory(
        private val inventoryRepository: ProductInventoryRepository,
        private val commerceRepository: CommerceRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeInventoryViewModel(inventoryRepository, commerceRepository) as T
        }
    }
}
