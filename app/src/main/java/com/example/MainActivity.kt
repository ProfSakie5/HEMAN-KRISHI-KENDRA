package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.firebase.PostAuthDestination
import com.example.databinding.ActivityMainBinding
import com.example.ui.account.AccountFragment
import com.example.ui.auth.CustomerRegistrationActivity
import com.example.ui.auth.LoginActivity
import com.example.ui.cart.CartFragment
import com.example.ui.catalog.CatalogFragment
import com.example.ui.common.BaseThemedActivity
import com.example.ui.home.HomeFragment
import com.example.ui.main.MainViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class MainActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityMainBinding

    val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            repository = appContainer.commerceRepository,
            businessConfigRepository = appContainer.businessConfigRepository
        )
    }

    private var currentTabId: Int = R.id.nav_home

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Strict Auth Gate: never render e-commerce UI or start Firestore listeners when unauthenticated.
        if (appContainer.sessionManager.currentUser == null) {
            startActivity(LoginActivity.createClearTaskIntent(this))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.fragmentContainer)
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(bottom = navBars.bottom)
            insets
        }

        if (savedInstanceState != null) {
            currentTabId = savedInstanceState.getInt(KEY_CURRENT_TAB, R.id.nav_home)
        } else {
            showTab(R.id.nav_home)
        }

        binding.bottomNavigation.selectedItemId = currentTabId
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            if (currentTabId != item.itemId) {
                showTab(item.itemId)
            }
            true
        }

        verifyCustomerProfileSession()
        observeSessionAndCartState()
        handleNavigationIntent(intent)
    }

    private fun verifyCustomerProfileSession() {
        lifecycleScope.launch {
            when (appContainer.sessionManager.resolvePostAuthDestination()) {
                is PostAuthDestination.Login -> {
                    startActivity(LoginActivity.createClearTaskIntent(this@MainActivity))
                    finish()
                }
                is PostAuthDestination.CustomerRegistration -> {
                    val intent = Intent(this@MainActivity, CustomerRegistrationActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
                is PostAuthDestination.Home -> Unit
                is PostAuthDestination.Error -> Unit
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNavigationIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_CURRENT_TAB, currentTabId)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        val targetTab = intent?.getIntExtra(EXTRA_SELECT_TAB, -1) ?: -1
        if (targetTab != -1) {
            binding.bottomNavigation.selectedItemId = targetTab
            showTab(targetTab)
        }
    }

    fun navigateToCatalog(categoryId: String? = null, focusSearch: Boolean = false) {
        mainViewModel.setSelectedCategory(categoryId)
        if (!focusSearch) {
            mainViewModel.setSearchQuery("")
        }
        binding.bottomNavigation.selectedItemId = R.id.nav_catalog
        showTab(R.id.nav_catalog)
    }

    private fun showTab(tabId: Int) {
        currentTabId = tabId
        val tag = "tab_$tabId"
        val existing = supportFragmentManager.findFragmentByTag(tag)
        val fragment: Fragment = existing ?: when (tabId) {
            R.id.nav_home -> HomeFragment()
            R.id.nav_catalog -> CatalogFragment()
            R.id.nav_cart -> CartFragment()
            R.id.nav_account -> AccountFragment()
            else -> HomeFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment, tag)
            .commit()
    }

    private fun observeSessionAndCartState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    appContainer.sessionManager.observeAuthState().collect { user ->
                        if (user == null) {
                            startActivity(LoginActivity.createClearTaskIntent(this@MainActivity))
                            finish()
                        }
                    }
                }
                launch {
                    mainViewModel.totalCartCount.collect { count ->
                        val badge = binding.bottomNavigation.getOrCreateBadge(R.id.nav_cart)
                        badge.isVisible = count > 0
                        badge.number = count
                    }
                }
                launch {
                    mainViewModel.uiMessages.collect { msg ->
                        Snackbar.make(binding.rootCoordinator, msg, Snackbar.LENGTH_SHORT)
                            .setAnchorView(binding.bottomNavigation)
                            .show()
                    }
                }
            }
        }
    }

    companion object {
        private const val KEY_CURRENT_TAB = "key_current_tab"
        const val EXTRA_SELECT_TAB = "extra_select_tab"
    }
}
