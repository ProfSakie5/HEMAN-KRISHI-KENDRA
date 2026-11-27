package com.example.data.remote

import com.example.data.local.entity.OrderWithDetails
import com.example.data.local.entity.ProductEntity

/**
 * Abstraction for integrating a future online backend (REST / GraphQL API over HTTPS with
 * authenticated customer sessions and cloud order synchronization) without rewriting UI screens.
 */
interface RemoteCommerceDataSource {
    val isRemoteBackendConfigured: Boolean
    suspend fun fetchCatalog(): Result<List<ProductEntity>>
    suspend fun submitOrder(order: OrderWithDetails): Result<String>
    suspend fun fetchOrderStatus(orderNumber: String): Result<String>
}

/**
 * Honest default implementation for local-only storage mode.
 * Never fabricates successful server synchronization or fake courier tracking responses.
 */
class LocalOnlyCommerceDataSource : RemoteCommerceDataSource {
    override val isRemoteBackendConfigured: Boolean = false

    override suspend fun fetchCatalog(): Result<List<ProductEntity>> =
        Result.failure(
            UnsupportedOperationException(
                "Local-only storage mode: Configure a secure HTTPS backend API to sync catalog updates."
            )
        )

    override suspend fun submitOrder(order: OrderWithDetails): Result<String> =
        Result.failure(
            UnsupportedOperationException(
                "Local-only storage mode: Orders are stored on this device and do not synchronize across devices until a backend API is configured."
            )
        )

    override suspend fun fetchOrderStatus(orderNumber: String): Result<String> =
        Result.failure(
            UnsupportedOperationException(
                "Live courier or server order tracking is not connected in local-only mode."
            )
        )
}
