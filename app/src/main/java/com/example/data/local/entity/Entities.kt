package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Room table storing agricultural product inventory (name, category, price, stock, HSN, GST).
 */
@Entity(
    tableName = "products",
    indices = [Index("categoryId"), Index("stockQuantity")]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val sku: String,
    val name: String,
    val categoryId: String,
    val shortDescription: String,
    val fullDescription: String,
    val usageGuidance: String,
    val unitLabel: String,
    val basePriceExclTax: Double,
    val gstRatePercent: Double,
    val hsnCode: String,
    val stockQuantity: Int,
    val imageResName: String,
    val isFeatured: Boolean,
    val isDemoSample: Boolean
)

@Entity(
    tableName = "cart_items",
    primaryKeys = ["userId", "productId"],
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("userId"), Index("productId")]
)
data class CartItemEntity(
    val userId: String,
    val productId: String,
    val quantity: Int,
    val addedAt: Long = System.currentTimeMillis()
)

data class CartItemWithProduct(
    @Embedded val cartItem: CartItemEntity,
    @Relation(
        parentColumn = "productId",
        entityColumn = "id"
    )
    val product: ProductEntity
)

@Entity(
    tableName = "wishlist_items",
    primaryKeys = ["userId", "productId"],
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("userId"), Index("productId")]
)
data class WishlistItemEntity(
    val userId: String,
    val productId: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class WishlistItemWithProduct(
    @Embedded val wishlistItem: WishlistItemEntity,
    @Relation(
        parentColumn = "productId",
        entityColumn = "id"
    )
    val product: ProductEntity
)

@Entity(tableName = "customer_profile")
data class CustomerProfileEntity(
    @PrimaryKey val userId: String = "",
    val fullName: String,
    val phoneNumber: String,
    val email: String,
    val stateName: String,
    val stateCode: String,
    val buyerGstin: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "delivery_addresses",
    indices = [Index("userId")]
)
data class DeliveryAddressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String = "",
    val label: String,
    val recipientName: String,
    val phoneNumber: String,
    val line1: String,
    val line2: String,
    val villageOrCity: String,
    val district: String,
    val stateName: String,
    val stateCode: String,
    val pincode: String,
    val landmark: String,
    val isDefault: Boolean = false
) {
    fun formattedAddress(): String = buildString {
        append(line1.trim())
        if (line2.isNotBlank()) append(", ").append(line2.trim())
        if (landmark.isNotBlank()) append(" (Near ").append(landmark.trim()).append(")")
        append(", ").append(villageOrCity.trim())
        if (district.isNotBlank()) append(", ").append(district.trim())
        append(", ").append(stateName.trim()).append(" (").append(stateCode.trim()).append(") - ").append(pincode.trim())
    }
}

@Entity(
    tableName = "orders",
    indices = [Index("userId")]
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String = "",
    val orderNumber: String,
    val customerName: String,
    val contactNumber: String,
    val deliveryAddressFormatted: String,
    val deliveryStateName: String,
    val deliveryStateCode: String,
    val buyerGstin: String,
    val subtotalExclTax: Double,
    val totalCgst: Double,
    val totalSgst: Double,
    val totalIgst: Double,
    val totalTax: Double,
    val shippingCharge: Double,
    val grandTotal: Double,
    val paymentMethod: String,
    val paymentStatus: String,
    val orderStatus: String,
    val isIntraState: Boolean,
    val invoiceNumber: String?,
    val invoiceGeneratedAt: Long?,
    val invoiceTaxPointApplied: String?,
    val isDemoOrder: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("orderId")]
)
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderId: Long,
    val productId: String,
    val productName: String,
    val sku: String,
    val hsnCode: String,
    val unitLabel: String,
    val quantity: Int,
    val unitBasePriceExclTax: Double,
    val gstRatePercent: Double,
    val taxableValue: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val igstAmount: Double,
    val lineTotalInclTax: Double
)

@Entity(
    tableName = "order_status_history",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("orderId")]
)
data class OrderStatusHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderId: Long,
    val status: String,
    val note: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class OrderWithDetails(
    @Embedded val order: OrderEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val items: List<OrderItemEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val statusHistory: List<OrderStatusHistoryEntity>
)
