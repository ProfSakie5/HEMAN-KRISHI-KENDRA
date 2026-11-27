package com.example

import android.app.Application
import com.example.data.firebase.AuthManager
import com.example.data.firebase.FirebaseRepository
import com.example.data.firebase.SessionManager
import com.example.data.local.AppDatabase
import com.example.data.preferences.BusinessConfigRepository
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.remote.LocalOnlyCommerceDataSource
import com.example.data.repository.CommerceRepository
import com.example.data.repository.DefaultCommerceRepository
import com.example.data.repository.ProductInventoryRepository
import com.example.ui.theme.ThemeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HemanKrishiApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set

    lateinit var productInventoryRepository: ProductInventoryRepository
        private set

    lateinit var themePreferencesRepository: ThemePreferencesRepository
        private set

    lateinit var businessConfigRepository: BusinessConfigRepository
        private set

    lateinit var authManager: AuthManager
        private set

    lateinit var firebaseRepository: FirebaseRepository
        private set

    lateinit var commerceRepository: CommerceRepository
        private set

    lateinit var sessionManager: SessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        productInventoryRepository = ProductInventoryRepository(database.productDao())
        themePreferencesRepository = ThemePreferencesRepository(this)
        businessConfigRepository = BusinessConfigRepository(this)
        authManager = AuthManager()
        firebaseRepository = FirebaseRepository(this)
        commerceRepository = DefaultCommerceRepository(
            database = database,
            productInventoryRepository = productInventoryRepository,
            businessConfigRepository = businessConfigRepository,
            remoteDataSource = LocalOnlyCommerceDataSource(),
            authManager = authManager
        )
        sessionManager = SessionManager(
            authManager = authManager,
            firebaseRepository = firebaseRepository,
            commerceRepository = commerceRepository
        )

        val initialTheme = themePreferencesRepository.getCurrentPreferencesBlocking()
        ThemeManager.applyNightMode(initialTheme.themeMode)

        appScope.launch {
            productInventoryRepository.ensureInitialInventorySeeded()
        }
    }
}
