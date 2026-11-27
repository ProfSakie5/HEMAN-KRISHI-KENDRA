package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.CartItemEntity
import com.example.data.local.entity.CartItemWithProduct
import com.example.data.local.entity.CustomerProfileEntity
import com.example.data.local.entity.DeliveryAddressEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.OrderStatusHistoryEntity
import com.example.data.local.entity.OrderWithDetails
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.WishlistItemEntity
import com.example.data.local.entity.WishlistItemWithProduct
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY isFeatured DESC, name ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isFeatured = 1 ORDER BY name ASC")
    fun observeFeaturedProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE categoryId = :categoryId ORDER BY isFeatured DESC, name ASC")
    fun observeProductsByCategory(categoryId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE stockQuantity > 0 ORDER BY isFeatured DESC, name ASC")
    fun observeInStockProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    fun observeProductById(productId: String): Flow<ProductEntity?>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getProductCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Query("UPDATE products SET stockQuantity = :newStock WHERE id = :productId")
    suspend fun updateStockQuantity(productId: String, newStock: Int)

    @Query("UPDATE products SET stockQuantity = stockQuantity - :delta WHERE id = :productId AND stockQuantity >= :delta")
    suspend fun decrementStock(productId: String, delta: Int): Int

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: String)
}

@Dao
interface CartDao {
    @Transaction
    @Query("SELECT * FROM cart_items WHERE userId = :userId ORDER BY addedAt DESC")
    fun observeCartItems(userId: String): Flow<List<CartItemWithProduct>>

    @Query("SELECT COALESCE(SUM(quantity), 0) FROM cart_items WHERE userId = :userId")
    fun observeTotalCartCount(userId: String): Flow<Int>

    @Query("SELECT * FROM cart_items WHERE userId = :userId AND productId = :productId LIMIT 1")
    suspend fun getCartItem(userId: String, productId: String): CartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCartItem(item: CartItemEntity)

    @Query("DELETE FROM cart_items WHERE userId = :userId AND productId = :productId")
    suspend fun removeCartItem(userId: String, productId: String)

    @Query("DELETE FROM cart_items WHERE userId = :userId")
    suspend fun clearCart(userId: String)
}

@Dao
interface WishlistDao {
    @Transaction
    @Query("SELECT * FROM wishlist_items WHERE userId = :userId ORDER BY addedAt DESC")
    fun observeWishlistItems(userId: String): Flow<List<WishlistItemWithProduct>>

    @Query("SELECT productId FROM wishlist_items WHERE userId = :userId")
    fun observeWishlistProductIds(userId: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM wishlist_items WHERE userId = :userId AND productId = :productId)")
    suspend fun isWishlisted(userId: String, productId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToWishlist(item: WishlistItemEntity)

    @Query("DELETE FROM wishlist_items WHERE userId = :userId AND productId = :productId")
    suspend fun removeFromWishlist(userId: String, productId: String)

    @Query("DELETE FROM wishlist_items WHERE userId = :userId")
    suspend fun clearWishlist(userId: String)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM customer_profile WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<CustomerProfileEntity?>

    @Query("SELECT * FROM customer_profile WHERE userId = :userId LIMIT 1")
    suspend fun getProfile(userId: String): CustomerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: CustomerProfileEntity)

    @Query("DELETE FROM customer_profile WHERE userId = :userId")
    suspend fun deleteProfile(userId: String)
}

@Dao
interface AddressDao {
    @Query("SELECT * FROM delivery_addresses WHERE userId = :userId ORDER BY isDefault DESC, id DESC")
    fun observeAddresses(userId: String): Flow<List<DeliveryAddressEntity>>

    @Query("SELECT * FROM delivery_addresses WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getAddressById(userId: String, id: Long): DeliveryAddressEntity?

    @Query("SELECT * FROM delivery_addresses WHERE userId = :userId AND isDefault = 1 LIMIT 1")
    suspend fun getDefaultAddress(userId: String): DeliveryAddressEntity?

    @Query("SELECT COUNT(*) FROM delivery_addresses WHERE userId = :userId")
    suspend fun getAddressCount(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAddress(address: DeliveryAddressEntity): Long

    @Update
    suspend fun updateAddress(address: DeliveryAddressEntity)

    @Query("UPDATE delivery_addresses SET isDefault = 0 WHERE userId = :userId")
    suspend fun clearDefaultFlags(userId: String)

    @Query("UPDATE delivery_addresses SET isDefault = 1 WHERE userId = :userId AND id = :addressId")
    suspend fun setDefaultAddress(userId: String, addressId: Long)

    @Query("DELETE FROM delivery_addresses WHERE userId = :userId AND id = :addressId")
    suspend fun deleteAddress(userId: String, addressId: Long)

    @Query("DELETE FROM delivery_addresses WHERE userId = :userId")
    suspend fun deleteAllAddressesForUser(userId: String)
}

@Dao
interface OrderDao {
    @Transaction
    @Query("SELECT * FROM orders WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAllOrders(userId: String): Flow<List<OrderWithDetails>>

    @Transaction
    @Query("SELECT * FROM orders WHERE userId = :userId AND id = :orderId LIMIT 1")
    fun observeOrderById(userId: String, orderId: Long): Flow<OrderWithDetails?>

    @Transaction
    @Query("SELECT * FROM orders WHERE userId = :userId AND id = :orderId LIMIT 1")
    suspend fun getOrderById(userId: String, orderId: Long): OrderWithDetails?

    @Query("SELECT COUNT(*) FROM orders")
    suspend fun getOrderCount(): Int

    @Insert
    suspend fun insertOrder(order: OrderEntity): Long

    @Insert
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    @Insert
    suspend fun insertStatusHistory(history: OrderStatusHistoryEntity)

    @Query("UPDATE orders SET orderStatus = :status WHERE userId = :userId AND id = :orderId")
    suspend fun updateOrderStatus(userId: String, orderId: Long, status: String)

    @Query("UPDATE orders SET paymentStatus = :paymentStatus WHERE userId = :userId AND id = :orderId")
    suspend fun updatePaymentStatus(userId: String, orderId: Long, paymentStatus: String)

    @Query("UPDATE orders SET invoiceNumber = :invoiceNumber, invoiceGeneratedAt = :generatedAt, invoiceTaxPointApplied = :taxPoint WHERE userId = :userId AND id = :orderId")
    suspend fun recordInvoiceMetadata(
        userId: String,
        orderId: Long,
        invoiceNumber: String,
        generatedAt: Long,
        taxPoint: String
    )

    @Query("DELETE FROM orders WHERE userId = :userId")
    suspend fun deleteAllOrdersForUser(userId: String)
}
