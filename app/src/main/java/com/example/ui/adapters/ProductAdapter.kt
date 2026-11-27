package com.example.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.data.local.entity.ProductEntity
import com.example.data.model.ProductCategory
import com.example.databinding.ItemProductCardBinding
import com.example.domain.gst.GstCalculator
import com.example.ui.common.Formatters

data class ProductUiItem(
    val product: ProductEntity,
    val isWishlisted: Boolean
)

class ProductAdapter(
    private val onProductClick: (ProductEntity) -> Unit,
    private val onAddToCartClick: (ProductEntity) -> Unit,
    private val onWishlistToggle: (ProductEntity) -> Unit
) : ListAdapter<ProductUiItem, ProductAdapter.ProductViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ProductViewHolder(
        private val binding: ItemProductCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ProductUiItem) {
            val context = binding.root.context
            val product = item.product
            val category = ProductCategory.fromId(product.categoryId)

            binding.ivProductImage.setImageResource(
                Formatters.resolveProductImageRes(context, product.imageResName)
            )
            binding.tvProductCategory.text = category.shortName
            binding.tvProductName.text = product.name
            binding.tvProductUnit.text = product.unitLabel

            val priceInclTax = GstCalculator.calculateUnitPriceInclTax(
                product.basePriceExclTax,
                product.gstRatePercent
            )
            binding.tvProductPriceIncl.text = Formatters.formatInr(priceInclTax)
            binding.tvProductTaxMeta.text = if (product.gstRatePercent <= 0.0) {
                "GST Exempt (0%) • HSN ${product.hsnCode}"
            } else {
                "Incl. ${product.gstRatePercent.toInt()}% GST • Base ${Formatters.formatInr(product.basePriceExclTax)}"
            }

            // Stock status badge
            when {
                product.stockQuantity <= 0 -> {
                    binding.tvStockBadge.text = "Out of Stock"
                    binding.tvStockBadge.setBackgroundColor(ContextCompat.getColor(context, R.color.status_error_bg))
                    binding.tvStockBadge.setTextColor(ContextCompat.getColor(context, R.color.status_error_fg))
                    binding.btnQuickAdd.isEnabled = false
                    binding.btnQuickAdd.text = context.getString(R.string.product_out_of_stock)
                }
                product.stockQuantity <= 10 -> {
                    binding.tvStockBadge.text = "Low Stock (${product.stockQuantity})"
                    binding.tvStockBadge.setBackgroundColor(ContextCompat.getColor(context, R.color.status_warning_bg))
                    binding.tvStockBadge.setTextColor(ContextCompat.getColor(context, R.color.status_warning_fg))
                    binding.btnQuickAdd.isEnabled = true
                    binding.btnQuickAdd.text = context.getString(R.string.product_add_to_cart)
                }
                else -> {
                    binding.tvStockBadge.text = "In Stock"
                    binding.tvStockBadge.setBackgroundColor(ContextCompat.getColor(context, R.color.status_success_bg))
                    binding.tvStockBadge.setTextColor(ContextCompat.getColor(context, R.color.status_success_fg))
                    binding.btnQuickAdd.isEnabled = true
                    binding.btnQuickAdd.text = context.getString(R.string.product_add_to_cart)
                }
            }

            binding.btnWishlistToggle.setIconResource(
                if (item.isWishlisted) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
            )
            binding.btnWishlistToggle.setOnClickListener { onWishlistToggle(product) }
            binding.btnQuickAdd.setOnClickListener { onAddToCartClick(product) }
            binding.root.setOnClickListener { onProductClick(product) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ProductUiItem>() {
            override fun areItemsTheSame(oldItem: ProductUiItem, newItem: ProductUiItem): Boolean =
                oldItem.product.id == newItem.product.id

            override fun areContentsTheSame(oldItem: ProductUiItem, newItem: ProductUiItem): Boolean =
                oldItem == newItem
        }
    }
}
