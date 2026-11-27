package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.firebase.AuthManager
import com.example.data.local.AppDatabase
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
import com.example.data.model.BusinessConfig
import com.example.data.model.InvoiceTaxPoint
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.preferences.BusinessConfigRepository
import com.example.data.remote.RemoteCommerceDataSource
import com.example.domain.gst.GstCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface CommerceRepository {
    val isRemoteSyncEnabled: Boolean
    suspend fun ensureSeedCatalogLoaded()
    fun observeAllProducts(): Flow<List<ProductEntity>>
    fun observeFeaturedProducts(): Flow<List<ProductEntity>>
    fun observeProductById(productId: String): Flow<ProductEntity?>
    fun observeCartItems(): Flow<List<CartItemWithProduct>>
    fun observeTotalCartCount(): Flow<Int>
    fun observeWishlistItems(): Flow<List<WishlistItemWithProduct>>
    fun observeWishlistIds(): Flow<List<String>>
    fun observeProfile(): Flow<CustomerProfileEntity?>
    fun observeAddresses(): Flow<List<DeliveryAddressEntity>>
    fun observeOrders(): Flow<List<OrderWithDetails>>
    fun observeOrderById(orderId: Long): Flow<OrderWithDetails?>

    suspend fun addToCart(productId: String, quantityToAdd: Int = 1): Result<Unit>
    suspend fun updateCartQuantity(productId: String, newQuantity: Int): Result<Unit>
    suspend fun removeFromCart(productId: String)
    suspend fun toggleWishlist(productId: String): Boolean
    suspend fun saveProfile(profile: CustomerProfileEntity)
    suspend fun ensurePrimaryAddressFromProfile(
        userId: String,
        recipientName: String,
        phoneNumber: String,
        deliveryAddress: String,
        city: String,
        stateName: String,
        stateCode: String,
        pinCode: String
    )
    suspend fun saveAddress(address: DeliveryAddressEntity): Long
    suspend fun deleteAddress(addressId: Long)
    suspend fun setDefaultAddress(addressId: Long)
    suspend fun purgeAllLocalDataForUser(userId: String)

    suspend fun placeCodOrder(
        customerName: String,
        contactNumber: String,
        address: DeliveryAddressEntity,
        buyerGstin: String,
        businessConfig: BusinessConfig
    ): Result<Long>

    suspend fun updateOrderStatus(orderId: Long, newStatus: OrderStatus, note: String): Result<Unit>
    suspend fun confirmCodPaymentCollected(orderId: Long, note: String): Result<Unit>
    suspend fun issueGstInvoiceIfEligible(
        orderId: Long,
        businessConfig: BusinessConfig,
        authorizedManualTrigger: Boolean = false
    ): Result<OrderWithDetails>
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultCommerceRepository(
    private val database: AppDatabase,
    private val productInventoryRepository: ProductInventoryRepository,
    private val businessConfigRepository: BusinessConfigRepository,
    private val remoteDataSource: RemoteCommerceDataSource,
    private val authManager: AuthManager
) : CommerceRepository {

    override val isRemoteSyncEnabled: Boolean
        get() = remoteDataSource.isRemoteBackendConfigured

    private fun requireActiveUserId(): String {
        return authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in to access your account data.")
    }

    override suspend fun ensureSeedCatalogLoaded() {
        productInventoryRepository.ensureInitialInventorySeeded()
    }

    override fun observeAllProducts(): Flow<List<ProductEntity>> =
        productInventoryRepository.allProducts

    override fun observeFeaturedProducts(): Flow<List<ProductEntity>> =
        productInventoryRepository.featuredProducts

    override fun observeProductById(productId: String): Flow<ProductEntity?> =
        productInventoryRepository.observeProductById(productId)

    override fun observeCartItems(): Flow<List<CartItemWithProduct>> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else database.cartDao().observeCartItems(uid)
        }

    override fun observeTotalCartCount(): Flow<Int> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(0)
            else database.cartDao().observeTotalCartCount(uid)
        }

    override fun observeWishlistItems(): Flow<List<WishlistItemWithProduct>> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else database.wishlistDao().observeWishlistItems(uid)
        }

    override fun observeWishlistIds(): Flow<List<String>> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else database.wishlistDao().observeWishlistProductIds(uid)
        }

    override fun observeProfile(): Flow<CustomerProfileEntity?> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(null)
            else database.profileDao().observeProfile(uid)
        }

    override fun observeAddresses(): Flow<List<DeliveryAddressEntity>> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else database.addressDao().observeAddresses(uid)
        }

    override fun observeOrders(): Flow<List<OrderWithDetails>> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else database.orderDao().observeAllOrders(uid)
        }

    override fun observeOrderById(orderId: Long): Flow<OrderWithDetails?> =
        authManager.observeAuthState().flatMapLatest { user ->
            val uid = user?.uid
            if (uid.isNullOrBlank()) flowOf(null)
            else database.orderDao().observeOrderById(uid, orderId)
        }

    override suspend fun addToCart(productId: String, quantityToAdd: Int): Result<Unit> {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to add items to your cart."))
        if (quantityToAdd <= 0) {
            return Result.failure(IllegalArgumentException("Quantity must be at least 1."))
        }
        val product = productInventoryRepository.getProductById(productId)
            ?: return Result.failure(IllegalStateException("Product not found."))
        if (product.stockQuantity <= 0) {
            return Result.failure(IllegalStateException("This product is currently out of stock."))
        }
        val existing = database.cartDao().getCartItem(uid, productId)
        val desiredQty = (existing?.quantity ?: 0) + quantityToAdd
        if (desiredQty > product.stockQuantity) {
            return Result.failure(
                IllegalStateException("Only ${product.stockQuantity} unit(s) available in stock.")
            )
        }
        database.cartDao().upsertCartItem(
            CartItemEntity(userId = uid, productId = productId, quantity = desiredQty)
        )
        return Result.success(Unit)
    }

    override suspend fun updateCartQuantity(productId: String, newQuantity: Int): Result<Unit> {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to update your cart."))
        if (newQuantity <= 0) {
            database.cartDao().removeCartItem(uid, productId)
            return Result.success(Unit)
        }
        val product = productInventoryRepository.getProductById(productId)
            ?: return Result.failure(IllegalStateException("Product not found."))
        if (newQuantity > product.stockQuantity) {
            return Result.failure(
                IllegalStateException("Maximum available stock is ${product.stockQuantity}.")
            )
        }
        database.cartDao().upsertCartItem(
            CartItemEntity(userId = uid, productId = productId, quantity = newQuantity)
        )
        return Result.success(Unit)
    }

    override suspend fun removeFromCart(productId: String) {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() } ?: return
        database.cartDao().removeCartItem(uid, productId)
    }

    override suspend fun toggleWishlist(productId: String): Boolean {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() } ?: return false
        val wishlistDao = database.wishlistDao()
        return if (wishlistDao.isWishlisted(uid, productId)) {
            wishlistDao.removeFromWishlist(uid, productId)
            false
        } else {
            wishlistDao.addToWishlist(WishlistItemEntity(userId = uid, productId = productId))
            true
        }
    }

    override suspend fun saveProfile(profile: CustomerProfileEntity) {
        val uid = profile.userId.ifBlank { authManager.currentUserId.orEmpty() }
        if (uid.isBlank()) return
        database.profileDao().saveProfile(profile.copy(userId = uid, updatedAt = System.currentTimeMillis()))
    }

    override suspend fun ensurePrimaryAddressFromProfile(
        userId: String,
        recipientName: String,
        phoneNumber: String,
        deliveryAddress: String,
        city: String,
        stateName: String,
        stateCode: String,
        pinCode: String
    ) {
        if (userId.isBlank() || deliveryAddress.isBlank()) return
        val addressDao = database.addressDao()
        if (addressDao.getAddressCount(userId) == 0) {
            addressDao.insertAddress(
                DeliveryAddressEntity(
                    userId = userId,
                    label = "Primary Delivery Address",
                    recipientName = recipientName.trim(),
                    phoneNumber = phoneNumber.trim(),
                    line1 = deliveryAddress.trim(),
                    line2 = "",
                    villageOrCity = city.trim(),
                    district = "",
                    stateName = stateName.trim(),
                    stateCode = stateCode.trim(),
                    pincode = pinCode.trim(),
                    landmark = "",
                    isDefault = true
                )
            )
        }
    }

    override suspend fun saveAddress(address: DeliveryAddressEntity): Long {
        val uid = requireActiveUserId()
        return database.withTransaction {
            val addressDao = database.addressDao()
            val shouldBeDefault = address.isDefault || addressDao.getDefaultAddress(uid) == null
            if (shouldBeDefault) {
                addressDao.clearDefaultFlags(uid)
            }
            val toSave = address.copy(userId = uid, isDefault = shouldBeDefault)
            if (toSave.id == 0L) {
                addressDao.insertAddress(toSave)
            } else {
                addressDao.updateAddress(toSave)
                toSave.id
            }
        }
    }

    override suspend fun deleteAddress(addressId: Long) {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() } ?: return
        database.addressDao().deleteAddress(uid, addressId)
    }

    override suspend fun setDefaultAddress(addressId: Long) {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() } ?: return
        database.withTransaction {
            database.addressDao().clearDefaultFlags(uid)
            database.addressDao().setDefaultAddress(uid, addressId)
        }
    }

    override suspend fun purgeAllLocalDataForUser(userId: String) {
        if (userId.isBlank()) return
        database.withTransaction {
            database.cartDao().clearCart(userId)
            database.wishlistDao().clearWishlist(userId)
            database.profileDao().deleteProfile(userId)
            database.addressDao().deleteAllAddressesForUser(userId)
            database.orderDao().deleteAllOrdersForUser(userId)
        }
    }

    override suspend fun placeCodOrder(
        customerName: String,
        contactNumber: String,
        address: DeliveryAddressEntity,
        buyerGstin: String,
        businessConfig: BusinessConfig
    ): Result<Long> {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to place a COD order."))

        val cartItems = database.cartDao().observeCartItems(uid).first()
        if (cartItems.isEmpty()) {
            return Result.failure(IllegalStateException("Your shopping cart is empty."))
        }

        for (item in cartItems) {
            if (item.product.stockQuantity < item.cartItem.quantity) {
                return Result.failure(
                    IllegalStateException(
                        "Insufficient stock for ${item.product.name}. Available: ${item.product.stockQuantity}"
                    )
                )
            }
        }

        val summary = GstCalculator.calculateOrderSummary(
            lines = cartItems.map {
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
            supplierStateCode = businessConfig.businessStateCode,
            recipientStateCode = address.stateCode,
            configuredShippingCharge = businessConfig.shippingChargeInr,
            freeShippingThreshold = businessConfig.freeShippingThresholdInr
        )

        val now = System.currentTimeMillis()
        val dateCode = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val orderCount = database.orderDao().getOrderCount() + 1
        val orderNumber = "HKK-$dateCode-${orderCount.toString().padStart(4, '0')}"

        val isDemo = businessConfig.isDemoCatalogActive || cartItems.any { it.product.isDemoSample }

        return try {
            val orderId = database.withTransaction {
                for (item in cartItems) {
                    val updated = productInventoryRepository.decrementStock(
                        item.product.id,
                        item.cartItem.quantity
                    )
                    if (!updated) {
                        throw IllegalStateException("Stock changed for ${item.product.name}. Please review cart.")
                    }
                }

                val insertedOrderId = database.orderDao().insertOrder(
                    OrderEntity(
                        userId = uid,
                        orderNumber = orderNumber,
                        customerName = customerName.trim(),
                        contactNumber = contactNumber.trim(),
                        deliveryAddressFormatted = address.formattedAddress(),
                        deliveryStateName = address.stateName,
                        deliveryStateCode = address.stateCode,
                        buyerGstin = buyerGstin.trim().uppercase(),
                        subtotalExclTax = summary.subtotalExclTax,
                        totalCgst = summary.totalCgst,
                        totalSgst = summary.totalSgst,
                        totalIgst = summary.totalIgst,
                        totalTax = summary.totalTax,
                        shippingCharge = summary.shippingCharge,
                        grandTotal = summary.grandTotal,
                        paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
                        paymentStatus = PaymentStatus.PENDING_COD.name,
                        orderStatus = OrderStatus.PLACED.name,
                        isIntraState = summary.isIntraState,
                        invoiceNumber = null,
                        invoiceGeneratedAt = null,
                        invoiceTaxPointApplied = null,
                        isDemoOrder = isDemo,
                        createdAt = now
                    )
                )

                val orderItems = summary.lines.map { line ->
                    OrderItemEntity(
                        orderId = insertedOrderId,
                        productId = line.productId,
                        productName = line.productName,
                        sku = line.sku,
                        hsnCode = line.hsnCode,
                        unitLabel = line.unitLabel,
                        quantity = line.quantity,
                        unitBasePriceExclTax = line.unitBasePriceExclTax,
                        gstRatePercent = line.gstRatePercent,
                        taxableValue = line.taxableValue,
                        cgstAmount = line.cgstAmount,
                        sgstAmount = line.sgstAmount,
                        igstAmount = line.igstAmount,
                        lineTotalInclTax = line.lineTotalInclTax
                    )
                }
                database.orderDao().insertOrderItems(orderItems)
                database.orderDao().insertStatusHistory(
                    OrderStatusHistoryEntity(
                        orderId = insertedOrderId,
                        status = OrderStatus.PLACED.name,
                        note = if (isDemo) {
                            "Cash on Delivery order recorded locally (Demo/Sample catalog mode). Payment status: Pending (COD)."
                        } else {
                            "Cash on Delivery order placed. Awaiting store confirmation. Payment status: Pending (COD)."
                        },
                        timestamp = now
                    )
                )
                database.cartDao().clearCart(uid)
                insertedOrderId
            }
            Result.success(orderId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateOrderStatus(orderId: Long, newStatus: OrderStatus, note: String): Result<Unit> {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to manage your order."))
        val existing = database.orderDao().getOrderById(uid, orderId)
            ?: return Result.failure(IllegalArgumentException("Order not found."))
        val currentStatus = OrderStatus.fromName(existing.order.orderStatus)
        if (currentStatus == OrderStatus.CANCELLED || currentStatus == OrderStatus.DELIVERED) {
            return Result.failure(IllegalStateException("Completed or cancelled orders cannot be transitioned further."))
        }
        database.withTransaction {
            database.orderDao().updateOrderStatus(uid, orderId, newStatus.name)
            if (newStatus == OrderStatus.CANCELLED) {
                database.orderDao().updatePaymentStatus(uid, orderId, PaymentStatus.CANCELLED.name)
            }
            database.orderDao().insertStatusHistory(
                OrderStatusHistoryEntity(
                    orderId = orderId,
                    status = newStatus.name,
                    note = note.ifBlank { "Order status updated to ${newStatus.displayName}." },
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return Result.success(Unit)
    }

    override suspend fun confirmCodPaymentCollected(orderId: Long, note: String): Result<Unit> {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to confirm COD payment."))
        val existing = database.orderDao().getOrderById(uid, orderId)
            ?: return Result.failure(IllegalArgumentException("Order not found."))
        if (existing.order.orderStatus == OrderStatus.CANCELLED.name) {
            return Result.failure(IllegalStateException("Cannot record COD payment for a cancelled order."))
        }
        database.withTransaction {
            database.orderDao().updatePaymentStatus(uid, orderId, PaymentStatus.COLLECTED_CONFIRMED.name)
            database.orderDao().insertStatusHistory(
                OrderStatusHistoryEntity(
                    orderId = orderId,
                    status = existing.order.orderStatus,
                    note = note.ifBlank { "Cash on Delivery payment collected and confirmed." },
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return Result.success(Unit)
    }

    override suspend fun issueGstInvoiceIfEligible(
        orderId: Long,
        businessConfig: BusinessConfig,
        authorizedManualTrigger: Boolean
    ): Result<OrderWithDetails> {
        val uid = authManager.currentUserId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to access GST invoices."))
        val details = database.orderDao().getOrderById(uid, orderId)
            ?: return Result.failure(IllegalArgumentException("Order not found."))

        val orderStatus = OrderStatus.fromName(details.order.orderStatus)
        if (orderStatus == OrderStatus.CANCELLED) {
            return Result.failure(IllegalStateException("Cannot issue a GST invoice for a cancelled order."))
        }

        if (!details.order.invoiceNumber.isNullOrBlank()) {
            return Result.success(details)
        }

        val eligible = GstCalculator.isEligibleForInvoiceAtStatus(
            orderStatus = orderStatus,
            taxPoint = businessConfig.invoiceTaxPoint,
            authorizedManualTrigger = authorizedManualTrigger
        )
        if (!eligible) {
            val guidance = when (businessConfig.invoiceTaxPoint) {
                InvoiceTaxPoint.ON_ORDER_CONFIRMATION ->
                    "Configured tax point requires the order to be Confirmed before generating a GST invoice."
                InvoiceTaxPoint.ON_DELIVERY_SUPPLY ->
                    "Configured tax point requires Delivery / Supply completion before generating a GST invoice."
                InvoiceTaxPoint.AUTHORIZED_MANUAL_ISSUE ->
                    "Configured tax point requires explicit authorized billing confirmation to issue the GST invoice."
            }
            return Result.failure(IllegalStateException(guidance))
        }

        val now = System.currentTimeMillis()
        val yearCode = SimpleDateFormat("yyMM", Locale.US).format(Date(now))
        val prefix = businessConfig.invoicePrefix.ifBlank { "HKK-INV" }
        val invoiceNo = "$prefix-$yearCode-${details.order.id.toString().padStart(5, '0')}"

        database.orderDao().recordInvoiceMetadata(
            userId = uid,
            orderId = orderId,
            invoiceNumber = invoiceNo,
            generatedAt = now,
            taxPoint = businessConfig.invoiceTaxPoint.name
        )
        val refreshed = database.orderDao().getOrderById(uid, orderId)
            ?: return Result.failure(IllegalStateException("Unable to reload updated order."))
        return Result.success(refreshed)
    }
}
