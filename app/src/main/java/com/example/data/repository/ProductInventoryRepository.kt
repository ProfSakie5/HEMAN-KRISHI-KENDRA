package com.example.data.repository

import com.example.data.local.SeedCatalogProvider
import com.example.data.local.dao.ProductDao
import com.example.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

/**
 * Dedicated Room Repository abstracting agricultural product inventory
 * (name, category, price, stock, HSN, GST) from ViewModels and UI layers.
 */
class ProductInventoryRepository(
    private val productDao: ProductDao
) {
    val allProducts: Flow<List<ProductEntity>> = productDao.observeAllProducts()

    val featuredProducts: Flow<List<ProductEntity>> = productDao.observeFeaturedProducts()

    fun observeByCategory(categoryId: String): Flow<List<ProductEntity>> =
        productDao.observeProductsByCategory(categoryId)

    fun observeInStockProducts(): Flow<List<ProductEntity>> =
        productDao.observeInStockProducts()

    fun observeProductById(productId: String): Flow<ProductEntity?> =
        productDao.observeProductById(productId)

    suspend fun getProductById(productId: String): ProductEntity? =
        productDao.getProductById(productId)

    suspend fun upsertProduct(product: ProductEntity) {
        productDao.upsertProduct(product)
    }

    suspend fun updateStock(productId: String, newStock: Int) {
        require(newStock >= 0) { "Stock quantity cannot be negative." }
        productDao.updateStockQuantity(productId, newStock)
    }

    suspend fun decrementStock(productId: String, quantity: Int): Boolean {
        if (quantity <= 0) return false
        return productDao.decrementStock(productId, quantity) > 0
    }

    suspend fun deleteProduct(productId: String) {
        productDao.deleteProductById(productId)
    }

    suspend fun ensureInitialInventorySeeded() {
        if (productDao.getProductCount() == 0) {
            productDao.insertAll(SeedCatalogProvider.buildSampleCatalog())
        }
    }
}
