package com.example.ui.product

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.data.local.entity.ProductEntity
import com.example.data.model.ProductCategory
import com.example.databinding.ActivityProductDetailBinding
import com.example.domain.gst.GstCalculator
import com.example.ui.checkout.CheckoutActivity
import com.example.ui.common.BaseThemedActivity
import com.example.ui.common.Formatters
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ProductDetailActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityProductDetailBinding
    private var productId: String = ""
    private var currentProduct: ProductEntity? = null
    private var selectedQty: Int = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.bottomActionBar)

        productId = intent.getStringExtra(EXTRA_PRODUCT_ID).orEmpty()
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnDetailQtyMinus.setOnClickListener {
            if (selectedQty > 1) {
                selectedQty--
                binding.tvDetailQty.text = selectedQty.toString()
            }
        }
        binding.btnDetailQtyPlus.setOnClickListener {
            val maxStock = currentProduct?.stockQuantity ?: 1
            if (selectedQty < maxStock) {
                selectedQty++
                binding.tvDetailQty.text = selectedQty.toString()
            } else {
                Snackbar.make(binding.root, "Maximum stock available: $maxStock", Snackbar.LENGTH_SHORT).show()
            }
        }

        binding.btnDetailWishlist.setOnClickListener {
            if (productId.isBlank()) return@setOnClickListener
            lifecycleScope.launch {
                val added = appContainer.commerceRepository.toggleWishlist(productId)
                Snackbar.make(
                    binding.root,
                    if (added) "Saved to wishlist" else "Removed from wishlist",
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }

        binding.btnDetailAddToCart.setOnClickListener {
            addSelectedToCart(goToCheckout = false)
        }

        binding.btnDetailBuyNow.setOnClickListener {
            addSelectedToCart(goToCheckout = true)
        }

        observeProduct()
    }

    private fun addSelectedToCart(goToCheckout: Boolean) {
        val product = currentProduct ?: return
        lifecycleScope.launch {
            val result = appContainer.commerceRepository.addToCart(product.id, selectedQty)
            if (result.isSuccess) {
                if (goToCheckout) {
                    startActivity(Intent(this@ProductDetailActivity, CheckoutActivity::class.java))
                } else {
                    Snackbar.make(
                        binding.root,
                        "Added $selectedQty × ${product.name} to cart",
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            } else {
                Snackbar.make(
                    binding.root,
                    result.exceptionOrNull()?.message ?: "Unable to add product",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun observeProduct() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    appContainer.commerceRepository.observeProductById(productId),
                    appContainer.commerceRepository.observeWishlistIds(),
                    appContainer.businessConfigRepository.businessConfigFlow
                ) { product, wishlistIds, config ->
                    Triple(product, wishlistIds.contains(productId), config.isDemoCatalogActive)
                }.collect { (product, isWishlisted, isDemoMode) ->
                    if (product == null) return@collect
                    currentProduct = product
                    bindProduct(product, isWishlisted, isDemoMode)
                }
            }
        }
    }

    private fun bindProduct(product: ProductEntity, isWishlisted: Boolean, isDemoMode: Boolean) {
        val category = ProductCategory.fromId(product.categoryId)
        binding.ivDetailImage.setImageResource(Formatters.resolveProductImageRes(this, product.imageResName))
        binding.chipDetailCategory.text = category.displayName
        binding.tvDetailName.text = product.name
        binding.tvDetailUnitSku.text = "${product.unitLabel} • SKU: ${product.sku} • HSN: ${product.hsnCode}"

        val priceIncl = GstCalculator.calculateUnitPriceInclTax(product.basePriceExclTax, product.gstRatePercent)
        val taxPerUnit = priceIncl - product.basePriceExclTax
        binding.tvDetailPriceIncl.text = "${Formatters.formatInr(priceIncl)} (Incl. GST)"
        binding.tvDetailTaxDetail.text = if (product.gstRatePercent <= 0.0) {
            "Base Price: ${Formatters.formatInr(product.basePriceExclTax)} • GST: 0% (Exempt Agricultural Item)"
        } else {
            "Base Price: ${Formatters.formatInr(product.basePriceExclTax)} + GST (${product.gstRatePercent.toInt()}%): ${Formatters.formatInr(taxPerUnit)}"
        }

        binding.tvDetailDemoLabel.visibility =
            if (product.isDemoSample || isDemoMode) View.VISIBLE else View.GONE

        binding.tvDetailDescription.text = product.fullDescription
        binding.tvDetailUsage.text = product.usageGuidance
        binding.tvDetailSpecs.text = buildString {
            appendLine("Category: ${category.displayName}")
            appendLine("Pack / Unit: ${product.unitLabel}")
            appendLine("SKU Code: ${product.sku}")
            appendLine("HSN Code: ${product.hsnCode}")
            appendLine("GST Slab: ${product.gstRatePercent.toInt()}%")
            append("Available Stock: ${product.stockQuantity} unit(s)")
        }

        binding.btnDetailWishlist.setIconResource(
            if (isWishlisted) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
        )

        if (product.stockQuantity <= 0) {
            binding.tvDetailStock.text = "Out of Stock"
            binding.tvDetailStock.setBackgroundColor(ContextCompat.getColor(this, R.color.status_error_bg))
            binding.tvDetailStock.setTextColor(ContextCompat.getColor(this, R.color.status_error_fg))
            binding.btnDetailAddToCart.isEnabled = false
            binding.btnDetailBuyNow.isEnabled = false
            binding.btnDetailQtyMinus.isEnabled = false
            binding.btnDetailQtyPlus.isEnabled = false
        } else {
            binding.tvDetailStock.text = "In Stock (${product.stockQuantity})"
            binding.tvDetailStock.setBackgroundColor(ContextCompat.getColor(this, R.color.status_success_bg))
            binding.tvDetailStock.setTextColor(ContextCompat.getColor(this, R.color.status_success_fg))
            binding.btnDetailAddToCart.isEnabled = true
            binding.btnDetailBuyNow.isEnabled = true
            binding.btnDetailQtyMinus.isEnabled = true
            binding.btnDetailQtyPlus.isEnabled = true
            if (selectedQty > product.stockQuantity) {
                selectedQty = product.stockQuantity
                binding.tvDetailQty.text = selectedQty.toString()
            }
        }
    }

    companion object {
        private const val EXTRA_PRODUCT_ID = "extra_product_id"

        fun createIntent(context: Context, productId: String): Intent =
            Intent(context, ProductDetailActivity::class.java).putExtra(EXTRA_PRODUCT_ID, productId)
    }
}
