package com.example.ui.wishlist

import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.example.databinding.ActivityWishlistBinding
import com.example.ui.adapters.ProductAdapter
import com.example.ui.adapters.ProductUiItem
import com.example.ui.common.BaseThemedActivity
import com.example.ui.product.ProductDetailActivity
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class WishlistActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityWishlistBinding
    private lateinit var adapter: ProductAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWishlistBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.rvWishlist)
        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = ProductAdapter(
            onProductClick = { product ->
                startActivity(ProductDetailActivity.createIntent(this, product.id))
            },
            onAddToCartClick = { product ->
                lifecycleScope.launch {
                    val result = appContainer.commerceRepository.addToCart(product.id, 1)
                    Snackbar.make(
                        binding.root,
                        if (result.isSuccess) "Added ${product.name} to cart"
                        else result.exceptionOrNull()?.message ?: "Could not add to cart",
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            },
            onWishlistToggle = { product ->
                lifecycleScope.launch {
                    appContainer.commerceRepository.toggleWishlist(product.id)
                    Snackbar.make(binding.root, "Removed from wishlist", Snackbar.LENGTH_SHORT).show()
                }
            }
        )

        binding.rvWishlist.layoutManager = GridLayoutManager(this, 2)
        binding.rvWishlist.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.commerceRepository.observeWishlistItems().collect { entries ->
                    val items = entries.map { ProductUiItem(it.product, isWishlisted = true) }
                    adapter.submitList(items)
                    binding.layoutWishlistEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    binding.rvWishlist.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
                }
            }
        }
    }
}
