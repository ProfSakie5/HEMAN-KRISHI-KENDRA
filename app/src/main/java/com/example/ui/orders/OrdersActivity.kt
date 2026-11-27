package com.example.ui.orders

import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.databinding.ActivityOrdersBinding
import com.example.ui.adapters.OrderListAdapter
import com.example.ui.common.BaseThemedActivity
import kotlinx.coroutines.launch

class OrdersActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityOrdersBinding
    private lateinit var adapter: OrderListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrdersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.rvOrders)
        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = OrderListAdapter { orderId ->
            startActivity(OrderDetailActivity.createIntent(this, orderId))
        }
        binding.rvOrders.layoutManager = LinearLayoutManager(this)
        binding.rvOrders.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.commerceRepository.observeOrders().collect { orders ->
                    adapter.submitList(orders)
                    binding.layoutOrdersEmpty.visibility = if (orders.isEmpty()) View.VISIBLE else View.GONE
                    binding.rvOrders.visibility = if (orders.isEmpty()) View.GONE else View.VISIBLE
                }
            }
        }
    }
}
