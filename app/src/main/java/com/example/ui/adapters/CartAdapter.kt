package com.example.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.data.local.entity.CartItemWithProduct
import com.example.databinding.ItemCartRowBinding
import com.example.domain.gst.GstCalculator
import com.example.ui.common.Formatters

class CartAdapter(
    private val onQuantityChanged: (productId: String, newQty: Int) -> Unit,
    private val onRemoveClicked: (productId: String) -> Unit,
    private val onItemClicked: (productId: String) -> Unit
) : ListAdapter<CartItemWithProduct, CartAdapter.CartViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val binding = ItemCartRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CartViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CartViewHolder(
        private val binding: ItemCartRowBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: CartItemWithProduct) {
            val context = binding.root.context
            val product = entry.product
            val qty = entry.cartItem.quantity

            binding.ivCartThumb.setImageResource(
                Formatters.resolveProductImageRes(context, product.imageResName)
            )
            binding.tvCartItemName.text = product.name
            val unitIncl = GstCalculator.calculateUnitPriceInclTax(product.basePriceExclTax, product.gstRatePercent)
            val lineTotal = unitIncl * qty
            binding.tvCartItemMeta.text =
                "${product.unitLabel} • Base ${Formatters.formatInr(product.basePriceExclTax)} + ${product.gstRatePercent.toInt()}% GST"
            binding.tvCartQty.text = qty.toString()
            binding.tvCartLineTotal.text = Formatters.formatInr(lineTotal)

            binding.btnQtyMinus.setOnClickListener {
                onQuantityChanged(product.id, qty - 1)
            }
            binding.btnQtyPlus.isEnabled = qty < product.stockQuantity
            binding.btnQtyPlus.setOnClickListener {
                onQuantityChanged(product.id, qty + 1)
            }
            binding.btnCartRemove.setOnClickListener {
                onRemoveClicked(product.id)
            }
            binding.root.setOnClickListener {
                onItemClicked(product.id)
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<CartItemWithProduct>() {
            override fun areItemsTheSame(oldItem: CartItemWithProduct, newItem: CartItemWithProduct): Boolean =
                oldItem.cartItem.productId == newItem.cartItem.productId

            override fun areContentsTheSame(oldItem: CartItemWithProduct, newItem: CartItemWithProduct): Boolean =
                oldItem == newItem
        }
    }
}
