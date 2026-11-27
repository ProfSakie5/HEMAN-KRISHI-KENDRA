package com.example.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CartItemWithProduct
import com.example.data.local.entity.CustomerProfileEntity
import com.example.data.local.entity.DeliveryAddressEntity
import com.example.data.model.BusinessConfig
import com.example.data.model.ProductCategory
import com.example.data.model.ProductSortOption
import com.example.data.preferences.BusinessConfigRepository
import com.example.data.repository.CommerceRepository
import com.example.domain.gst.GstCalculator
import com.example.ui.adapters.ProductUiItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogFilterState(
    val query: String = "",
    val selectedCategoryId: String? = null,
    val inStockOnly: Boolean = false,
    val gstRateFilter: Double? = null,
    val sortOption: ProductSortOption = ProductSortOption.FEATURED
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() || selectedCategoryId != null || inStockOnly ||
            gstRateFilter != null || sortOption != ProductSortOption.FEATURED
}

data class CartUiSummary(
    val items: List<CartItemWithProduct>,
    val taxSummary: GstCalculator.OrderTaxSummary
)

class MainViewModel(
    private val repository: CommerceRepository,
    private val businessConfigRepository: BusinessConfigRepository
) : ViewModel() {

    private val _filterState = MutableStateFlow(CatalogFilterState())
    val filterState: StateFlow<CatalogFilterState> = _filterState.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>()
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    val businessConfig: StateFlow<BusinessConfig> = businessConfigRepository.businessConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessConfig())

    val totalCartCount: StateFlow<Int> = repository.observeTotalCartCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val customerProfile: StateFlow<CustomerProfileEntity?> = repository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val defaultAddress: StateFlow<DeliveryAddressEntity?> = repository.observeAddresses()
        .combine(MutableStateFlow(Unit)) { list, _ ->
            list.firstOrNull { it.isDefault } ?: list.firstOrNull()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val featuredProducts: StateFlow<List<ProductUiItem>> = combine(
        repository.observeFeaturedProducts(),
        repository.observeWishlistIds()
    ) { products, wishIds ->
        val wishSet = wishIds.toSet()
        products.map { ProductUiItem(it, wishSet.contains(it.id)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredProducts: StateFlow<List<ProductUiItem>> = combine(
        repository.observeAllProducts(),
        repository.observeWishlistIds(),
        _filterState
    ) { products, wishIds, filter ->
        val wishSet = wishIds.toSet()
        val q = filter.query.trim().lowercase()
        val filtered = products.filter { p ->
            val matchesCategory = filter.selectedCategoryId == null || p.categoryId == filter.selectedCategoryId
            val matchesStock = !filter.inStockOnly || p.stockQuantity > 0
            val matchesGst = filter.gstRateFilter == null || p.gstRatePercent == filter.gstRateFilter
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.hsnCode.lowercase().contains(q) ||
                p.shortDescription.lowercase().contains(q) ||
                ProductCategory.fromId(p.categoryId).displayName.lowercase().contains(q)
            matchesCategory && matchesStock && matchesGst && matchesQuery
        }

        val sorted = when (filter.sortOption) {
            ProductSortOption.FEATURED -> filtered.sortedWith(
                compareByDescending<com.example.data.local.entity.ProductEntity> { it.isFeatured }
                    .thenBy { it.name }
            )
            ProductSortOption.PRICE_LOW_TO_HIGH -> filtered.sortedBy {
                GstCalculator.calculateUnitPriceInclTax(it.basePriceExclTax, it.gstRatePercent)
            }
            ProductSortOption.PRICE_HIGH_TO_LOW -> filtered.sortedByDescending {
                GstCalculator.calculateUnitPriceInclTax(it.basePriceExclTax, it.gstRatePercent)
            }
            ProductSortOption.NAME_ASC -> filtered.sortedBy { it.name }
            ProductSortOption.GST_RATE_ASC -> filtered.sortedBy { it.gstRatePercent }
        }

        sorted.map { ProductUiItem(it, wishSet.contains(it.id)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cartUiSummary: StateFlow<CartUiSummary> = combine(
        repository.observeCartItems(),
        businessConfig,
        defaultAddress
    ) { items, config, address ->
        val summary = GstCalculator.calculateOrderSummary(
            lines = items.map {
                GstCalculator.TaxableLineInput(
                    productId = it.product.id,
                    productName = it.product.name,
                    sku = it.product.sku,
                    hsnCode = it.product.hsnCode,
                    unitLabel = it.product.unitLabel,
                    quantity = it.cartItem.quantity,
                    unitBasePriceExclTax = it.product.basePriceExclTax,
                    gstRatePercent = it.product.gstRatePercent
                )
            },
            supplierStateCode = config.businessStateCode,
            recipientStateCode = address?.stateCode ?: config.businessStateCode,
            configuredShippingCharge = config.shippingChargeInr,
            freeShippingThreshold = config.freeShippingThresholdInr
        )
        CartUiSummary(items = items, taxSummary = summary)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        CartUiSummary(
            items = emptyList(),
            taxSummary = GstCalculator.calculateOrderSummary(emptyList(), "", "", 0.0, 0.0)
        )
    )

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(query = query)
    }

    fun setSelectedCategory(categoryId: String?) {
        _filterState.value = _filterState.value.copy(selectedCategoryId = categoryId)
    }

    fun setInStockOnly(inStockOnly: Boolean) {
        _filterState.value = _filterState.value.copy(inStockOnly = inStockOnly)
    }

    fun setGstRateFilter(gstRate: Double?) {
        _filterState.value = _filterState.value.copy(gstRateFilter = gstRate)
    }

    fun setSortOption(option: ProductSortOption) {
        _filterState.value = _filterState.value.copy(sortOption = option)
    }

    fun resetFilters() {
        _filterState.value = CatalogFilterState()
    }

    fun addToCart(productId: String, quantity: Int = 1) {
        viewModelScope.launch {
            val result = repository.addToCart(productId, quantity)
            if (result.isSuccess) {
                _uiMessages.emit("Added to cart")
            } else {
                _uiMessages.emit(result.exceptionOrNull()?.message ?: "Unable to add to cart")
            }
        }
    }

    fun updateCartQuantity(productId: String, newQty: Int) {
        viewModelScope.launch {
            val result = repository.updateCartQuantity(productId, newQty)
            if (result.isFailure) {
                _uiMessages.emit(result.exceptionOrNull()?.message ?: "Unable to update quantity")
            }
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch {
            repository.removeFromCart(productId)
            _uiMessages.emit("Item removed from cart")
        }
    }

    fun toggleWishlist(productId: String) {
        viewModelScope.launch {
            val added = repository.toggleWishlist(productId)
            _uiMessages.emit(if (added) "Saved to wishlist" else "Removed from wishlist")
        }
    }

    fun saveCustomerProfile(profile: CustomerProfileEntity) {
        viewModelScope.launch {
            repository.saveProfile(profile)
            _uiMessages.emit("Profile saved")
        }
    }

    class Factory(
        private val repository: CommerceRepository,
        private val businessConfigRepository: BusinessConfigRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, businessConfigRepository) as T
        }
    }
}
