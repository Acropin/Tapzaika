package com.acropin.owner.data.repository

import com.acropin.owner.data.local.EasySetupDao
import com.acropin.owner.data.local.EasySetupStateEntity
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.*
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.ApiClient
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BusinessDiscountsResponseDto
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.DiscountOfferDto
import com.acropin.owner.payment.CashfreePaymentGateway
import com.acropin.owner.payment.MerchantKycSubmission
import com.acropin.owner.payment.PaymentGateway
import com.acropin.owner.payment.PaymentResult
import com.acropin.owner.data.remote.OwnerCatalog
import com.acropin.owner.data.remote.OriginRevenue
import com.acropin.owner.data.remote.TableCreation
import com.acropin.owner.BuildConfig
import com.acropin.owner.data.remote.OwnerCatalogCategory
import com.acropin.owner.data.remote.OwnerCatalogDishUpdate
import com.acropin.owner.data.remote.MenuReplacement
import com.acropin.owner.data.remote.OwnerIdentityApiService
import com.acropin.owner.data.remote.OwnerIdentityRequest
import com.acropin.owner.data.remote.OwnerRegistrationRequest
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import retrofit2.Response
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

sealed interface OwnerAuthenticationResult {
    data class Authenticated(val activeRestaurantSlug: String, val restaurantCount: Int) : OwnerAuthenticationResult
    data object RegistrationRequired : OwnerAuthenticationResult
}

class StaffBusyException(val rateLimited: Boolean, val exhausted: Boolean = false) : IOException()

class MenuThemeApiException(
    val httpCode: Int,
    override val message: String,
    val isOffline: Boolean = false
) : Exception(message)

class AcropinRepository(
    private val overrideApiService: AcropinApiService? = null,
    private val overrideOwnerIdentityApiService: OwnerIdentityApiService? = null,
    overridePaymentGateway: PaymentGateway? = null
) {

    private val paymentGateway: PaymentGateway =
        overridePaymentGateway ?: CashfreePaymentGateway { getOrCreateApiService() }

    internal var catalogOverride: com.acropin.owner.data.remote.OwnerCatalogApi? = null
    private fun catalogService(url: String) = catalogOverride ?: ApiClient.createCatalogService(url)
    private var apiService: AcropinApiService? = overrideApiService
    private var apiServiceBaseUrl: String? = null
    private var preferencesStore: OwnerPreferencesStore? = null
    private var easySetupDao: EasySetupDao? = null
    private val secureRandom = SecureRandom()

    private val _session = MutableStateFlow(OwnerSession())
    val session: StateFlow<OwnerSession> = _session.asStateFlow()
    // Preview data is a separate debug-only state, never an Owner authentication session.
    private var previewMode = false

    private val _settings = MutableStateFlow(RestaurantSettings())
    val settings: StateFlow<RestaurantSettings> = _settings.asStateFlow()

    private val _easySetupCompleted = MutableStateFlow(false)
    val easySetupCompleted: StateFlow<Boolean> = _easySetupCompleted.asStateFlow()

    private val _homeRevenue = MutableStateFlow<OriginRevenue?>(null)
    val homeRevenue = _homeRevenue.asStateFlow()
    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    private val _menuItems = MutableStateFlow<List<MenuItem>>(emptyList())
    val menuItems: StateFlow<List<MenuItem>> = _menuItems.asStateFlow()
    private val _liveMenuCategories = MutableStateFlow<List<String>>(emptyList())
    val liveMenuCategories = _liveMenuCategories.asStateFlow()
    private val menuLock = Mutex()
    private var loadedMenuAccess: MenuAccess? = null
    private var loadedMenuCategories: List<OwnerCatalogCategory>? = null

    private val _tables = MutableStateFlow<List<DiningTable>>(emptyList())
    val tables: StateFlow<List<DiningTable>> = _tables.asStateFlow()

    private val _staffMembers = MutableStateFlow<List<StaffMember>>(emptyList())
    val staffMembers: StateFlow<List<StaffMember>> = _staffMembers.asStateFlow()

    private val _offersSettings = MutableStateFlow(OffersDiscountSettings())
    val offersSettings: StateFlow<OffersDiscountSettings> = _offersSettings.asStateFlow()

    private val _cashfreeCredentials = MutableStateFlow(CashfreeCredentials())
    val cashfreeCredentials: StateFlow<CashfreeCredentials> = _cashfreeCredentials.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        if (BuildConfig.DEBUG) {
            previewMode = true
            bootstrapData()
        }
    }

    private fun RestaurantSettings.withoutMerchantData() = copy(
        cashfreeLegalName = "", cashfreePanNumber = "", cashfreeGstin = "",
        cashfreeBankAccountNumber = "", cashfreeIfscCode = "", cashfreeUpiId = "",
        cashfreeAccountType = "BUSINESS", cashfreeClientIdMasked = "",
        cashfreeCredentialsConfigured = false, cashfreeEnvironment = "SANDBOX",
        cashfreeKycStatus = "NOT_SUBMITTED", cashfreeKycMessage = "", cashfreeKycVerifiedAt = null
    )

    fun attachPersistence(store: OwnerPreferencesStore) {
        if (preferencesStore != null) return
        preferencesStore = store
        var loadedSettings = store.loadSettings(_settings.value)
        var loadedSession = store.loadSession(_session.value)
        if (loadedSettings.serverBaseUrl.trimEnd('/') == "https://acropin.com" &&
            BuildConfig.ACROPIN_BASE_URL == "https://tapzaikamenu.acropin.com") {
            loadedSettings = loadedSettings.copy(serverBaseUrl = BuildConfig.ACROPIN_BASE_URL)
            store.saveSettings(loadedSettings)
        }
        val tokenIsBackendSession = loadedSession.authToken.matches(
            Regex("^[a-fA-F0-9]{64}$")
        )
        val legacySingleTenantSession = loadedSession.availableRestaurants.isEmpty() &&
            loadedSession.isLoggedIn &&
            loadedSession.authProvider == "GOOGLE" &&
            loadedSession.role.equals("OWNER", ignoreCase = true) &&
            tokenIsBackendSession &&
            loadedSession.restaurantId.matches(Regex("[a-z0-9][a-z0-9_-]{1,79}")) &&
            loadedSession.tokenExpiresAtMillis > System.currentTimeMillis()
        if (legacySingleTenantSession) {
            // PR #5 persisted one verified tenant token. Migrate it into the multi-tenant
            // representation without changing the opaque server-issued bearer value.
            loadedSession = loadedSession.copy(
                availableRestaurants = listOf(
                    OwnerRestaurantSession(
                        slug = loadedSession.restaurantId,
                        name = loadedSettings.name.ifBlank { loadedSession.restaurantId },
                        sessionToken = loadedSession.authToken,
                        expiresAtMillis = loadedSession.tokenExpiresAtMillis
                    )
                )
            )
            store.saveSession(loadedSession)
        }
        val activeTenantSession = loadedSession.availableRestaurants.firstOrNull {
            it.slug == loadedSession.restaurantId &&
                it.sessionToken == loadedSession.authToken &&
                it.isUsable()
        }
        val validOwnerSession = loadedSession.isLoggedIn &&
            loadedSession.authProvider == "GOOGLE" &&
            loadedSession.role.equals("OWNER", ignoreCase = true) &&
            tokenIsBackendSession &&
            loadedSession.tokenExpiresAtMillis > System.currentTimeMillis() &&
            activeTenantSession != null

        if (loadedSession.isLoggedIn && !validOwnerSession) {
            loadedSession = loadedSession.copy(
                restaurantId = "",
                authToken = "",
                isLoggedIn = false,
                role = "",
                tokenExpiresAtMillis = 0L,
                availableRestaurants = loadedSession.availableRestaurants.filter { it.isUsable() }
            )
            loadedSettings = loadedSettings.withoutMerchantData().copy(
                restaurantId = "",
                businessSlug = "",
                name = "",
                restaurantAddress = "",
                easySetupCompleted = false,
                cashfreeCredentialsConfigured = false,
                cashfreeClientIdMasked = "",
                cashfreeKycVerifiedAt = null
            )
            store.saveSettings(loadedSettings)
            store.saveSession(loadedSession)
        } else if (validOwnerSession &&
            (loadedSettings.businessSlug != activeTenantSession.slug ||
                loadedSettings.restaurantId != activeTenantSession.slug)
        ) {
            loadedSettings = loadedSettings.withoutMerchantData().copy(
                restaurantId = activeTenantSession.slug,
                businessSlug = activeTenantSession.slug,
                name = activeTenantSession.name,
                restaurantAddress = "",
                logoUrl = "",
                customHeaderImage = "",
                customMenuBackgroundImageUri = "",
                easySetupCompleted = false
            )
            store.saveSettings(loadedSettings)
        }
        previewMode = BuildConfig.DEBUG &&
            !validOwnerSession &&
            !loadedSession.explicitlySignedOut &&
            loadedSession.authProvider != "GOOGLE"
        // Never let bootstrapped demo data reappear after sign-in, registration-required,
        // an expired session, or an explicit logout.
        if (!previewMode) clearRestaurantData()
        if (loadedSettings.ownerName.isBlank() && loadedSession.isGoogleConnected && loadedSession.displayName.isNotBlank()) {
            loadedSettings = loadedSettings.copy(ownerName = loadedSession.displayName)
            store.saveSettings(loadedSettings)
        }
        _settings.value = loadedSettings
        _easySetupCompleted.value = loadedSettings.easySetupCompleted
        _session.value = loadedSession
        if (BuildConfig.DEBUG) {
            _staffMembers.value = store.loadStaffMembers(_staffMembers.value)
        } else {
            _staffMembers.value = emptyList()
            store.saveStaffMembers(emptyList())
        }
        // Legacy preferences have no tenant id. Only preview data can use that cache.
        restoreOffers()
        val loadedCreds = store.loadCashfreeCredentials(store.credentialsScope(loadedSettings))
        _cashfreeCredentials.value = loadedCreds
        if (loadedCreds.hasCredentials && !loadedSettings.cashfreeCredentialsConfigured) {
            _settings.value = loadedSettings.copy(
                cashfreeEnvironment = loadedCreds.environment,
                cashfreeClientIdMasked = maskSecretIdentifier(loadedCreds.clientId),
                cashfreeCredentialsConfigured = true
            )
        }
    }

    fun attachRoomDatabase(dao: EasySetupDao) {
        if (easySetupDao == null) {
            easySetupDao = dao
        }
    }

    fun observeRoomEasySetupState(): Flow<EasySetupStateEntity?>? = easySetupDao?.observeState()

    suspend fun syncEasySetupStateFromRoom() {
        val dao = easySetupDao ?: return
        val tenant = _settings.value.businessSlug
        val existing = dao.getState()
        if (tenant != _settings.value.businessSlug) return
        if (existing != null && existing.activeTenantSlug == tenant) {
            _easySetupCompleted.value = existing.isCompleted
            if (_settings.value.easySetupCompleted != existing.isCompleted) {
                val synced = _settings.value.copy(easySetupCompleted = existing.isCompleted)
                _settings.value = synced
                preferencesStore?.saveSettings(synced)
            }
        } else {
            val initialCompleted = _settings.value.easySetupCompleted
            dao.upsertState(
                EasySetupStateEntity(
                    id = 1,
                    isCompleted = initialCompleted,
                    completedAtMillis = if (initialCompleted) System.currentTimeMillis() else null,
                    activeTenantSlug = _settings.value.businessSlug
                )
            )
            _easySetupCompleted.value = initialCompleted
        }
    }

    fun applyObservedEasySetupState(entity: EasySetupStateEntity?) {
        if (entity == null || entity.activeTenantSlug != _settings.value.businessSlug) return
        if (_easySetupCompleted.value != entity.isCompleted) {
            _easySetupCompleted.value = entity.isCompleted
        }
        if (_settings.value.easySetupCompleted != entity.isCompleted) {
            _settings.value = _settings.value.copy(easySetupCompleted = entity.isCompleted)
        }
    }

    fun updateApiService(baseUrl: String) {
        if (overrideApiService != null) return
        if (apiServiceBaseUrl != baseUrl) {
            apiService = null
            apiServiceBaseUrl = null
        }
    }

    private fun getOrCreateApiService(): AcropinApiService? {
        overrideApiService?.let { return it }
        val baseUrl = _settings.value.serverBaseUrl
        val existing = apiService
        if (existing != null && apiServiceBaseUrl == baseUrl) {
            return existing
        }
        return try {
            ApiClient.createService(baseUrl).also {
                apiService = it
                apiServiceBaseUrl = baseUrl
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getOwnerIdentityApiService(): OwnerIdentityApiService? {
        overrideOwnerIdentityApiService?.let { return it }
        return runCatching { ApiClient.createOwnerIdentityService(_settings.value.serverBaseUrl) }.getOrNull()
    }

    private fun ownerApiError(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
        val message = runCatching {
            val json = JSONObject(raw)
            json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
        }.getOrNull()
        return message ?: when (response.code()) {
            400 -> "The server rejected the Owner details. Check the restaurant information."
            401 -> "Google identity could not be verified. Sign in again."
            403 -> "This Google account does not have Owner access to that restaurant."
            409 -> "That restaurant URL is already in use. Choose another restaurant name."
            429 -> "Too many sign-in attempts. Wait briefly and retry."
            503 -> "Owner sign-in is not configured on the server yet."
            else -> "Owner service returned HTTP ${response.code()}. Try again."
        }
    }

    private fun applyOwnerIdentityResponse(
        body: com.acropin.owner.data.remote.OwnerIdentityResponse,
        displayNameFallback: String,
        photoUrl: String,
        preferredSlug: String? = null
    ): OwnerAuthenticationResult {
        val staff = body.staff ?: throw IOException("The server did not return a verified Owner identity.")
        val verifiedEmail = staff.email.trim()
        if (staff.id.isBlank() || !verifiedEmail.contains("@")) {
            throw IOException("The server returned an invalid verified Owner identity.")
        }
        val activeMemberships = body.memberships
            .filter { it.active && it.role.equals("owner", ignoreCase = true) }
            .associateBy { it.restaurant }
        val sessions = body.restaurants.mapNotNull { restaurant ->
            val membership = activeMemberships[restaurant.slug]
            if (membership == null || restaurant.id != restaurant.slug) return@mapNotNull null
            val session = OwnerRestaurantSession(
                slug = restaurant.slug,
                name = restaurant.name.trim().ifBlank { restaurant.slug },
                sessionToken = restaurant.sessionToken,
                expiresAtMillis = restaurant.expiresAt,
                payLaterSecret = restaurant.payLaterSecret
            )
            session.takeIf { it.isUsable() }
        }.distinctBy { it.slug }
        if (sessions.isEmpty() && (body.restaurants.isNotEmpty() || activeMemberships.isNotEmpty())) {
            throw IOException("The server returned no usable restaurant Owner session. Sign in again; do not register a duplicate restaurant.")
        }
        if (sessions.isEmpty()) {
            // Google identity is verified, but no restaurant Owner membership exists yet.
            // Do not retain an older account's session or any older tenant's data.
            clearRestaurantData()
            val signedInIdentity = _session.value.copy(
                ownerEmail = verifiedEmail,
                restaurantId = "",
                role = "",
                authToken = "",
                isLoggedIn = false,
                displayName = staff.name.trim().ifBlank { displayNameFallback.trim() },
                photoUrl = photoUrl.trim(),
                authProvider = "GOOGLE",
                signedInAtMillis = System.currentTimeMillis(),
                tokenExpiresAtMillis = 0L,
                explicitlySignedOut = false,
                availableRestaurants = emptyList()
            )
            _session.value = signedInIdentity
            previewMode = false
            val cleanSettings = _settings.value.withoutMerchantData().copy(
                restaurantId = "",
                businessSlug = "",
                ownerName = signedInIdentity.displayName,
                name = "",
                restaurantAddress = "",
                logoUrl = "",
                customHeaderImage = "",
                customMenuBackgroundImageUri = "",
                easySetupCompleted = false
            )
            _settings.value = cleanSettings
            _easySetupCompleted.value = false
            preferencesStore?.saveSession(signedInIdentity)
            preferencesStore?.saveSettings(cleanSettings)
            return OwnerAuthenticationResult.RegistrationRequired
        }

        val selected = sessions.firstOrNull { it.slug == preferredSlug }
            ?: sessions.firstOrNull { it.slug == body.activeRestaurantId }
            ?: sessions.first()
        if (body.activeRestaurantId == selected.slug && body.token != null && body.token != selected.sessionToken) {
            throw IOException("The Owner session response contained mismatched restaurant tokens.")
        }
        val previous = _session.value
        if (previous.authToken != selected.sessionToken || previous.restaurantId != selected.slug ||
            previous.ownerEmail != verifiedEmail) {
            clearRestaurantData()
        }
        val verifiedName = staff.name.trim().ifBlank { displayNameFallback.trim() }
        val nextSession = OwnerSession(
            ownerEmail = verifiedEmail,
            restaurantId = selected.slug,
            role = "OWNER",
            authToken = selected.sessionToken,
            isLoggedIn = true,
            displayName = verifiedName,
            photoUrl = photoUrl.trim(),
            authProvider = "GOOGLE",
            signedInAtMillis = System.currentTimeMillis(),
            tokenExpiresAtMillis = selected.expiresAtMillis,
            explicitlySignedOut = false,
            availableRestaurants = sessions
        )
        _session.value = nextSession
        previewMode = false
        val sameTenant = _settings.value.businessSlug == selected.slug
        updateSettings(_settings.value.copy(
            restaurantId = selected.slug,
            businessSlug = selected.slug,
            ownerName = verifiedName,
            name = selected.name,
            restaurantAddress = if (sameTenant) _settings.value.restaurantAddress else "",
            logoUrl = if (sameTenant) _settings.value.logoUrl else "",
            customHeaderImage = if (sameTenant) _settings.value.customHeaderImage else "",
            customMenuBackgroundImageUri = if (sameTenant) _settings.value.customMenuBackgroundImageUri else "",
            easySetupCompleted = if (sameTenant) _settings.value.easySetupCompleted else false
        ))
        preferencesStore?.saveSession(nextSession)
        return OwnerAuthenticationResult.Authenticated(selected.slug, sessions.size)
    }

    suspend fun authenticateWithGoogle(
        idToken: String,
        displayName: String,
        photoUrl: String
    ): Result<OwnerAuthenticationResult> {
        val credential = idToken.trim()
        if (credential.length > 8192 || credential.split('.').size != 3) {
            return Result.failure(IllegalArgumentException("A valid Google ID token is required."))
        }
        // Drop debug-only demo data before a real identity attempt; failed sign-in must not leave preview access active.
        if (isPreview()) logout()
        val api = getOwnerIdentityApiService()
            ?: return Result.failure(IOException("Owner identity service is unavailable. Check the HTTPS API URL."))
        return try {
            val response = api.exchangeGoogleIdentity(OwnerIdentityRequest(credential))
            if (!response.isSuccessful) throw IOException(ownerApiError(response))
            val body = response.body() ?: throw IOException("Owner identity service returned an empty response.")
            Result.success(applyOwnerIdentityResponse(body, displayName, photoUrl))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun registerOwnerRestaurant(
        idToken: String,
        restaurantName: String
    ): Result<OwnerAuthenticationResult> {
        val credential = idToken.trim()
        val cleanName = restaurantName.trim()
        if (credential.length > 8192 || credential.split('.').size != 3) {
            return Result.failure(IllegalStateException("Your verified Google sign-in expired. Sign in again before registering."))
        }
        if (cleanName.length !in 2..100) {
            return Result.failure(IllegalArgumentException("Restaurant name must contain 2 to 100 characters."))
        }
        val api = getOwnerIdentityApiService()
            ?: return Result.failure(IOException("Owner identity service is unavailable. Check the HTTPS API URL."))
        return try {
            // Let the central Worker generate the slug and enforce uniqueness atomically.
            val response = api.registerRestaurant(OwnerRegistrationRequest(credential, cleanName, null))
            if (!response.isSuccessful) throw IOException(ownerApiError(response))
            val body = response.body() ?: throw IOException("Restaurant registration returned an empty response.")
            val result = applyOwnerIdentityResponse(body, _session.value.displayName, _session.value.photoUrl, body.activeRestaurantId)
            if (result !is OwnerAuthenticationResult.Authenticated) {
                throw IOException("The server did not confirm an active Owner membership for the new restaurant.")
            }
            Result.success(result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    fun hasActiveOwnerSession(nowMillis: Long = System.currentTimeMillis()): Boolean {
        // Debug preview is useful for local UI interactions but never grants backend access.
        val current = _session.value
        return current.isLoggedIn && current.authProvider == "GOOGLE" && current.role == "OWNER" &&
            current.authToken.matches(Regex("[a-fA-F0-9]{64}")) && current.tokenExpiresAtMillis > nowMillis &&
            current.availableRestaurants.any {
                it.slug == current.restaurantId && it.sessionToken == current.authToken && it.isUsable(nowMillis)
            }
    }

    fun selectOwnerRestaurant(slug: String): Result<Unit> {
        val cleanSlug = slug.trim().lowercase(Locale.US)
        val current = _session.value
        val selected = current.availableRestaurants.firstOrNull { it.slug == cleanSlug }
            ?: return Result.failure(IllegalArgumentException("This restaurant is not in your verified Owner memberships. Sign in again to refresh access."))
        if (!selected.isUsable()) {
            return Result.failure(IllegalStateException("The Owner session for this restaurant has expired. Sign in with Google again."))
        }
        if (!hasActiveOwnerSession()) {
            return Result.failure(IllegalStateException("Your Owner session has expired. Sign in with Google again."))
        }
        if (current.restaurantId == selected.slug) return Result.success(Unit)
        clearRestaurantData()
        val switched = current.copy(
            restaurantId = selected.slug,
            role = "OWNER",
            authToken = selected.sessionToken,
            tokenExpiresAtMillis = selected.expiresAtMillis
        )
        _session.value = switched
        val updated = _settings.value.copy(
            restaurantId = selected.slug,
            businessSlug = selected.slug,
            name = selected.name,
            restaurantAddress = "",
            logoUrl = "",
            customHeaderImage = "",
            customMenuBackgroundImageUri = "",
            easySetupCompleted = false
        )
        updateSettings(updated)
        preferencesStore?.saveSession(switched)
        return Result.success(Unit)
    }

    suspend fun refreshOwnerMemberships(): Result<List<OwnerRestaurantSession>> {
        if (!hasActiveOwnerSession()) return Result.failure(IllegalStateException("Sign in with Google to refresh Owner access."))
        val current = _session.value
        val api = getOwnerIdentityApiService() ?: return Result.failure(IOException("Owner identity service is unavailable."))
        return try {
            val response = api.getMemberships("Bearer ${current.authToken}")
            if (!response.isSuccessful) {
                if (response.code() == 401 || response.code() == 403) expireOwnerSession()
                throw IOException(ownerApiError(response))
            }
            val memberships = response.body()?.memberships.orEmpty()
                .filter { it.active && it.role.equals("owner", ignoreCase = true) }
                .associateBy { it.restaurant }
            val valid = current.availableRestaurants.mapNotNull { cached ->
                val membership = memberships[cached.slug] ?: return@mapNotNull null
                if (!cached.isUsable()) return@mapNotNull null
                cached.copy(name = membership.name?.trim()?.takeIf { it.isNotEmpty() } ?: cached.name)
            }
            if (valid.none { it.slug == current.restaurantId && it.sessionToken == current.authToken }) {
                expireOwnerSession()
                throw IOException("This restaurant no longer has an active Owner membership.")
            }
            val updated = _session.value.copy(availableRestaurants = valid)
            _session.value = updated
            preferencesStore?.saveSession(updated)
            Result.success(valid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private fun expireOwnerSession() {
        val current = _session.value
        clearRestaurantData()
        previewMode = false
        val expired = current.copy(
            authToken = "",
            isLoggedIn = false,
            tokenExpiresAtMillis = 0L,
            availableRestaurants = emptyList(),
            explicitlySignedOut = false
        )
        _session.value = expired
        _settings.value = _settings.value.withoutMerchantData()
        preferencesStore?.saveSettings(_settings.value)
        preferencesStore?.saveSession(expired)
    }

    suspend fun revokeOwnerSessions(tokens: List<String>) {
        val api = getOwnerIdentityApiService() ?: return
        tokens.asSequence().filter { it.matches(Regex("[a-fA-F0-9]{64}")) }.distinct().forEach { token ->
            runCatching { api.revokeSession("Bearer $token") }
        }
    }

    fun warmUpNonCriticalClients() {
        getOrCreateApiService()
    }

    private fun bootstrapData() {
        val now = System.currentTimeMillis()
        val oneDayAgo = now - 86400000L
        val oct26 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 26, 14, 30, 0)
        }.timeInMillis

        val initialOrders = listOf(
            Order(
                id = "ORD-9204",
                tableNumber = "Table 6",
                customerName = "Sneha Kulkarni",
                customerPhone = "+91 98330 21904",
                items = listOf(
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 1),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 2),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 1)
                ),
                subtotal = 840.0,
                taxAmount = 42.0,
                totalAmount = 882.0,
                status = OrderStatus.IN_KITCHEN,
                paymentState = PaymentState.UNPAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 600000L,
                notes = "Rotating QR verified · Cash at table",
                isAttentionRequired = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9201",
                tableNumber = "Table 4",
                customerName = "Rohan Mehta",
                customerPhone = "+91 98201 44321",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 1, "Crispy & extra mint chutney"),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 2),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 2)
                ),
                subtotal = 1000.0,
                taxAmount = 50.0,
                totalAmount = 1050.0,
                status = OrderStatus.RECEIVED,
                paymentState = PaymentState.PENDING_VERIFICATION,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 720000L,
                isAttentionRequired = true
            ),
            Order(
                id = "ORD-9198",
                tableNumber = "Table 8",
                customerName = "Ananya Iyer",
                customerPhone = "+91 98112 00412",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 1),
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 1),
                    OrderItem("m5", "Jeera Basmati Rice", 220.0, 1)
                ),
                subtotal = 1020.0,
                taxAmount = 51.0,
                totalAmount = 1071.0,
                status = OrderStatus.IN_KITCHEN,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 3600000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9195",
                tableNumber = "Patio 2",
                customerName = "Vikram Singhania",
                customerPhone = "+91 99008 33100",
                items = listOf(
                    OrderItem("m7", "Gulab Jamun Flambé", 240.0, 2),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 1)
                ),
                subtotal = 660.0,
                taxAmount = 33.0,
                totalAmount = 693.0,
                status = OrderStatus.READY_TO_SERVE,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 5400000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9189",
                tableNumber = "Table 12",
                customerName = "Priya Sharma",
                customerPhone = "+91 97410 88299",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 2),
                    OrderItem("m8", "Fresh Mango Lassi", 160.0, 2)
                ),
                subtotal = 1040.0,
                taxAmount = 52.0,
                totalAmount = 1092.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = oneDayAgo - 7200000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9185",
                tableNumber = "Table 5",
                customerName = "Sameer Sen",
                customerPhone = "+91 98220 55112",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 2),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 3)
                ),
                subtotal = 1260.0,
                taxAmount = 63.0,
                totalAmount = 1323.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = oneDayAgo - 14400000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9182",
                tableNumber = "Booth VIP-1",
                customerName = "Kabir Deshmukh",
                customerPhone = "+91 98450 12099",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 2),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 4),
                    OrderItem("m8", "Fresh Mango Lassi", 160.0, 2)
                ),
                subtotal = 1720.0,
                taxAmount = 86.0,
                totalAmount = 1806.0,
                status = OrderStatus.DELIVERED,
                paymentState = PaymentState.UNPAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = oct26,
                notes = "Rotating QR verified · Paying by Cash",
                isAttentionRequired = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9177",
                tableNumber = "Table 2",
                customerName = "Nisha Kapoor",
                customerPhone = "+91 99100 44211",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 2),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 1)
                ),
                subtotal = 900.0,
                taxAmount = 45.0,
                totalAmount = 945.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = oct26 - 3600000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9174",
                tableNumber = "Table 3",
                customerName = "Devika Rao",
                customerPhone = "+91 98210 11882",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 2),
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 2),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 4)
                ),
                subtotal = 2160.0,
                taxAmount = 108.0,
                totalAmount = 2268.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 2 * 86400000L - 3600000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9171",
                tableNumber = "Patio 1",
                customerName = "Arjun Malhotra",
                customerPhone = "+91 98114 77210",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 2),
                    OrderItem("m5", "Jeera Basmati Rice", 220.0, 2),
                    OrderItem("m7", "Gulab Jamun Flambé", 240.0, 1)
                ),
                subtotal = 1400.0,
                taxAmount = 70.0,
                totalAmount = 1470.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 3 * 86400000L - 5400000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9168",
                tableNumber = "Booth VIP-1",
                customerName = "Siddharth Jain",
                customerPhone = "+91 98440 99311",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 3),
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 2),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 5),
                    OrderItem("m7", "Gulab Jamun Flambé", 240.0, 2)
                ),
                subtotal = 3200.0,
                taxAmount = 160.0,
                totalAmount = 3360.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 4 * 86400000L - 7200000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9163",
                tableNumber = "Table 7",
                customerName = "Meenakshi Verma",
                customerPhone = "+91 98711 22409",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 3),
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 2),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 2)
                ),
                subtotal = 2200.0,
                taxAmount = 110.0,
                totalAmount = 2310.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 5 * 86400000L - 3600000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9159",
                tableNumber = "Table 9",
                customerName = "Raghavendra Menon",
                customerPhone = "+91 98990 10543",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 2),
                    OrderItem("m5", "Jeera Basmati Rice", 220.0, 2),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 2)
                ),
                subtotal = 1640.0,
                taxAmount = 82.0,
                totalAmount = 1722.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 6 * 86400000L - 5400000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9152",
                tableNumber = "Table 1",
                customerName = "Neha Bhatia",
                customerPhone = "+91 98119 40210",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 3),
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 2),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 4)
                ),
                subtotal = 2400.0,
                taxAmount = 120.0,
                totalAmount = 2520.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 9 * 86400000L - 3600000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9146",
                tableNumber = "Booth VIP-1",
                customerName = "Karanbir Gill",
                customerPhone = "+91 98204 88109",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 4),
                    OrderItem("m3", "Dal Makhani Slow-Simmered", 380.0, 3),
                    OrderItem("m7", "Gulab Jamun Flambé", 240.0, 4)
                ),
                subtotal = 3780.0,
                taxAmount = 189.0,
                totalAmount = 3969.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 14 * 86400000L - 7200000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9139",
                tableNumber = "Patio 2",
                customerName = "Aditi Rao",
                customerPhone = "+91 98455 11902",
                items = listOf(
                    OrderItem("m1", "Paneer Tikka Charcoal", 360.0, 2),
                    OrderItem("m5", "Jeera Basmati Rice", 220.0, 2),
                    OrderItem("m8", "Fresh Mango Lassi", 160.0, 3)
                ),
                subtotal = 1640.0,
                taxAmount = 82.0,
                totalAmount = 1722.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 20 * 86400000L - 5400000L,
                staffReleased = true,
                isRotatingQrApproved = true
            ),
            Order(
                id = "ORD-9131",
                tableNumber = "Table 10",
                customerName = "Harshvardhan Joshi",
                customerPhone = "+91 99110 73214",
                items = listOf(
                    OrderItem("m2", "Smoked Chicken Tikka", 420.0, 3),
                    OrderItem("m4", "Truffle Butter Naan", 140.0, 6),
                    OrderItem("m6", "Kashmiri Kahwa", 180.0, 3)
                ),
                subtotal = 2640.0,
                taxAmount = 132.0,
                totalAmount = 2772.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 25 * 86400000L - 3600000L,
                staffReleased = true,
                isRotatingQrApproved = true
            )
        )

        val initialMenu = listOf(
            MenuItem(
                id = "m1",
                name = "Paneer Tikka Charcoal",
                description = "Cottage cheese cubes marinated in spiced yogurt and charred in clay tandoor with bell peppers.",
                price = 360.0,
                category = "Starters",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1599488615731-7e5c2823ff28?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 15,
                spicyLevel = 2
            ),
            MenuItem(
                id = "m2",
                name = "Smoked Chicken Tikka",
                description = "Tender chicken boneless skewers basted in mustard oil, fenugreek, and smoked deghi mirch.",
                price = 420.0,
                category = "Starters",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1610057099443-fde8c4d50f91?w=500&auto=format&fit=crop&q=60",
                isVeg = false,
                prepTimeMinutes = 18,
                spicyLevel = 2
            ),
            MenuItem(
                id = "m3",
                name = "Dal Makhani Slow-Simmered",
                description = "Black urad lentils slow-cooked overnight with churned white butter and vine-ripe tomato purée.",
                price = 380.0,
                category = "Mains",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1546833999-b9f581a1996d?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 10,
                spicyLevel = 1
            ),
            MenuItem(
                id = "m4",
                name = "Truffle Butter Naan",
                description = "Clay-oven baked flatbread brushed with black truffle butter and sea salt crystals.",
                price = 140.0,
                category = "Breads & Rice",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1601050690597-df0568f70950?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 6,
                spicyLevel = 0
            ),
            MenuItem(
                id = "m5",
                name = "Jeera Basmati Rice",
                description = "Aromatic aged long grain basmati steamed with roasted royal cumin and whole whole spices.",
                price = 220.0,
                category = "Breads & Rice",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1512058564366-18510be2db19?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 8,
                spicyLevel = 0
            ),
            MenuItem(
                id = "m6",
                name = "Kashmiri Kahwa",
                description = "Traditional green tea infused with saffron strands, whole cinnamon, green cardamom, and slivered almonds.",
                price = 180.0,
                category = "Beverages",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1576092768241-dec231879fc3?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 5,
                spicyLevel = 0
            ),
            MenuItem(
                id = "m7",
                name = "Gulab Jamun Flambé",
                description = "Reduced milk dumplings soaked in cardamom rose syrup, flamed at service with spiced liqueur.",
                price = 240.0,
                category = "Desserts",
                isAvailable = true,
                imageUrl = "https://images.unsplash.com/photo-1589301760014-d929f3979dbc?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 7,
                spicyLevel = 0
            ),
            MenuItem(
                id = "m8",
                name = "Fresh Mango Lassi",
                description = "Thick hung curd whipped with Alphonso mango pulp and garnished with crushed pistachios.",
                price = 160.0,
                category = "Beverages",
                isAvailable = false, // Out of stock to demonstrate toggle
                imageUrl = "https://images.unsplash.com/photo-1553787499-6f9133860278?w=500&auto=format&fit=crop&q=60",
                isVeg = true,
                prepTimeMinutes = 5,
                spicyLevel = 0
            )
        )

        val initialTables = listOf(
            createDiningTableRecord("Table 1", "Indoor Dining", 2, System.currentTimeMillis() - 3600000),
            createDiningTableRecord("Table 4", "Indoor Dining", 4, System.currentTimeMillis() - 900000),
            createDiningTableRecord("Table 8", "Indoor Dining", 4, System.currentTimeMillis() - 1800000),
            createDiningTableRecord("Patio 2", "Outdoor Patio", 4, System.currentTimeMillis() - 1200000),
            createDiningTableRecord("Booth VIP-1", "VIP Lounge", 6, System.currentTimeMillis() - 400000)
        )

        val initialStaff = listOf(
            StaffMember(
                id = "stf_01",
                name = "Aarav Patel",
                role = "Floor Manager",
                pin = "2580",
                isActive = true
            ),
            StaffMember(
                id = "stf_02",
                name = "Meera Nair",
                role = "Cashier",
                pin = "4491",
                isActive = true
            )
        )

        _orders.value = initialOrders
        _menuItems.value = initialMenu
        _tables.value = initialTables
        _staffMembers.value = initialStaff
    }

    private val _isRetrying = MutableStateFlow(false)
    val isRetrying = _isRetrying.asStateFlow()
    private val _busyRateLimited = MutableStateFlow<Boolean?>(null)
    val busyRateLimited = _busyRateLimited.asStateFlow()
    private val _busyExhausted = MutableStateFlow(false)
    val busyExhausted = _busyExhausted.asStateFlow()
    private var activeRetries = 0

    private suspend fun <T> withBusyRetry(request: suspend () -> Response<T>?): Response<T>? {
        val started = System.nanoTime()
        var attempt = 0
        var announced = false
        var exhausted = false
        try {
            while (true) {
                val response = request()
                val code = response?.code()
                if (code != 429 && code != 503) return response
                if (!announced) {
                    announced = true
                    activeRetries++
                }
                _busyRateLimited.value = code == 429
                _busyExhausted.value = false
                _isRetrying.value = true
                val header = response.headers()["Retry-After"]?.toLongOrNull()?.coerceIn(0, 60) ?: 0L
                val wait = maxOf(header * 1000, (400L shl attempt.coerceAtMost(4))) + Random.nextLong(300)
                attempt++
                val remaining = 30_000 - (System.nanoTime() - started) / 1_000_000
                if (wait >= remaining) {
                    if (remaining > 0) delay(remaining)
                    _isOffline.value = true
                    _busyExhausted.value = true
                    exhausted = true
                    throw StaffBusyException(code == 429, exhausted = true)
                }
                delay(wait)
            }
        } finally {
            if (announced) activeRetries--
            if (activeRetries == 0) {
                _isRetrying.value = false
                if (!exhausted) {
                    _busyRateLimited.value = null
                    _busyExhausted.value = false
                }
            }
        }
    }

    private var restaurantRevision = 0L
    private var orderRevision = 0L
    private val tableLock = Mutex()

    private fun offerScope(): String? {
        if (isPreview()) return ""
        val access = liveMenuAccess() ?: return null
        // Never put bearer credentials into preference keys.
        return "|${access.baseUrl}|${access.slug}|${_session.value.ownerEmail}"
    }

    private fun restoreOffers() {
        _offersSettings.value = offerScope()?.let { preferencesStore?.loadOffersSettings(scope = it) }
            ?: OffersDiscountSettings()
    }

    private var discountRevision = 0L
    private var discountsLoadedForSession = false

    private fun clearRestaurantData() {
        restaurantRevision++
        _isLoading.value = false
        _isOffline.value = false
        discountRevision++
        discountsLoadedForSession = false
        _offersSettings.value = OffersDiscountSettings()
        orderRevision++
        _homeRevenue.value = null
        _orders.value = emptyList()
        _tables.value = emptyList()
        _menuItems.value = emptyList()
        loadedMenuAccess = null
        loadedMenuCategories = null
        _liveMenuCategories.value = emptyList()
        stockChanges.clear()
    }

    private fun isPreview() = BuildConfig.DEBUG && previewMode

    fun isPreviewMode(): Boolean = isPreview()

    suspend fun refreshOrders(includeRevenue: Boolean = false): Result<List<Order>> {
        if (_isLoading.value) return Result.success(_orders.value)
        val access = liveMenuAccess()
        val revision = orderRevision
        val restaurant = restaurantRevision
        if (access == null && overrideApiService == null) return Result.success(_orders.value)
        _isLoading.value = true
        return try {
            val response = if (access != null) null else withBusyRetry {
                getOrCreateApiService()?.getOrders(
                    token = "Bearer ${_session.value.authToken}",
                    tenantId = _session.value.restaurantId
                )
            }
            var report: OriginRevenue? = null
            val incoming = if (access != null || response?.code() == 404 || response?.code() == 405) {
                val origin = withBusyRetry {
                    if (revision != orderRevision) return@withBusyRetry null
                    if (includeRevenue && access != null) {
                        val offset = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000
                        catalogService(access.baseUrl).homeOrders(access.token, access.slug, offset)
                    } else {
                        getOrCreateApiService()?.getCustomerOriginOrders(access?.token ?: "Bearer ${_session.value.authToken}", access?.slug ?: activeBusinessKey())
                    }
                }
                if (access != null && revision == orderRevision && origin?.code() in listOf(401, 403)) {
                    _orders.value = emptyList()
                    _homeRevenue.value = null
                }
                val page = origin?.takeIf { it.isSuccessful }?.body()
                if (includeRevenue && access != null) report = page?.revenue?.takeIf { it.validFor(access.slug) }
                page?.orders?.map { it.toOwnerOrder() }
            } else response?.takeIf { it.isSuccessful }?.body()
            if (revision != orderRevision || access != liveMenuAccess()) return Result.success(_orders.value)
            if (incoming != null) {
                if (includeRevenue && access != null) _homeRevenue.value = report
                val unique = incoming.distinctBy { it.id }
                _orders.value = if (access == null) applyAutoAcceptIfEnabled(unique) else unique
                _busyRateLimited.value = null
                _busyExhausted.value = false
                _isOffline.value = false
            } else {
                _isOffline.value = true
                return Result.failure(IOException("Could not refresh orders."))
            }
            Result.success(_orders.value)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            if (restaurant == restaurantRevision && revision == orderRevision) _isOffline.value = true
            Result.failure(e)
        } finally {
            if (restaurant == restaurantRevision) _isLoading.value = false
        }
    }

    private fun applyAutoAcceptIfEnabled(orders: List<Order>): List<Order> {
        if (!_settings.value.autoAcceptOrders) return orders
        return orders.map { order ->
            if (order.status == OrderStatus.RECEIVED && order.paymentState.isAuthoritativeConfirmed) {
                order.copy(status = OrderStatus.IN_KITCHEN, isAttentionRequired = false)
            } else {
                order
            }
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus, reason: String? = null): Result<Order> {
        val localPreview = isPreview()
        if (_isOffline.value && !localPreview) {
            return Result.failure(IllegalStateException("Cannot modify order status while offline. Server authority required."))
        }

        val currentOrder = _orders.value.find { it.id == orderId }
            ?: return Result.failure(IllegalArgumentException("Order $orderId not found."))

        // Enforce valid state transitions
        val allowed = currentOrder.status.nextAllowedActions()
        if (!allowed.contains(newStatus)) {
            return Result.failure(IllegalStateException("Transition from ${currentOrder.status.label} to ${newStatus.label} is not permitted."))
        }

        // If transitioning to COMPLETED, require authoritative payment confirmation
        if (newStatus == OrderStatus.COMPLETED && !currentOrder.paymentState.isAuthoritativeConfirmed) {
            return Result.failure(IllegalStateException("Cannot complete order before authoritative payment confirmation. Current state: ${currentOrder.paymentState.label}."))
        }

        val approvedByQr = currentOrder.isRotatingQrApproved ||
            (currentOrder.status == OrderStatus.RECEIVED && newStatus == OrderStatus.IN_KITCHEN)

        val service = if (localPreview) null else getOrCreateApiService()
        if (service == null && !localPreview) return Result.failure(IOException("The order could not be updated."))
        if (service != null) {
            val token = "Bearer ${_session.value.authToken}"
            try {
                val access = liveMenuAccess()
                val response = if (access != null) null else withBusyRetry {
                    service.updateOrderStatus(token, _session.value.restaurantId, orderId, StatusUpdateRequest(newStatus.name, reason))
                }
                val updated = if (access != null || response?.code() == 404 || response?.code() == 405) {
                    val originStatus = when (newStatus) {
                        OrderStatus.RECEIVED -> "Order placed"
                        OrderStatus.IN_KITCHEN -> "Order accepted"
                        OrderStatus.READY_TO_SERVE -> "Ready to serve"
                        OrderStatus.DELIVERED, OrderStatus.COMPLETED -> "Completed"
                        OrderStatus.CANCELLED -> "Cancelled"
                    }
                    val payload = buildMap {
                        put("status", originStatus)
                        if (reason != null) put("cancelReason", reason)
                    }
                    val origin = withBusyRetry { service.updateCustomerOriginOrder(token, orderId, payload) }
                    origin?.takeIf { it.isSuccessful }?.body()?.order?.toOwnerOrder()
                } else response?.takeIf { it.isSuccessful }?.body()
                if (updated == null || updated.id != orderId || access != liveMenuAccess()) return Result.failure(IOException("The order could not be updated."))
                orderRevision++
                _orders.update { orders -> orders.map { if (it.id == orderId) updated else it } }
                return Result.success(updated)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: StaffBusyException) {
                return Result.failure(error)
            } catch (_: Exception) {
                return Result.failure(IOException("The order could not be updated."))
            }
        }

        val updated = currentOrder.copy(
            status = newStatus,
            isRotatingQrApproved = approvedByQr,
            isAttentionRequired = (newStatus == OrderStatus.RECEIVED) ||
                (!currentOrder.paymentState.isAuthoritativeConfirmed && currentOrder.paymentMethod == PaymentMethod.CASH)
        )
        _orders.value = _orders.value.map { if (it.id == orderId) updated else it }
        return Result.success(updated)
    }

    suspend fun approveRotatingQrOrder(orderId: String, markCashPayment: Boolean = false): Result<Order> {
        val current = _orders.value.firstOrNull { it.id == orderId }
            ?: return Result.failure(IllegalArgumentException("Order $orderId was not found. Refresh orders."))
        if (current.status != OrderStatus.RECEIVED) {
            return Result.failure(IllegalStateException("This order is no longer awaiting QR approval."))
        }
        val session = _session.value
        val service = getOrCreateApiService()
            ?: return Result.failure(IllegalStateException("Check the restaurant server address and retry."))
        val request = StatusUpdateRequest(
            status = OrderStatus.IN_KITCHEN.name,
            reason = if (markCashPayment) "Rotating QR approved · Cash" else "Rotating QR approved",
            isRotatingQrApproved = true,
            paymentMethod = if (markCashPayment) PaymentMethod.CASH else null
        )
        return try {
            val token = "Bearer ${session.authToken}"
            val response = withBusyRetry {
                service.updateOrderStatus(token, session.restaurantId, orderId, request)
            }
            val confirmed = if (response?.code() == 404 || response?.code() == 405) {
                val origin = withBusyRetry {
                    service.updateCustomerOriginOrder(token, orderId, mapOf(
                        "qrApproval" to if (markCashPayment) "cash_due" else "approve"
                    ))
                }
                origin?.takeIf { it.isSuccessful }?.body()?.order?.toOwnerOrder()
            } else {
                response?.takeIf { it.isSuccessful }?.body()
            }
            if (confirmed == null || confirmed.id != orderId || confirmed.status != OrderStatus.IN_KITCHEN ||
                !confirmed.isRotatingQrApproved || (markCashPayment && confirmed.paymentMethod != PaymentMethod.CASH)
            ) {
                return Result.failure(IllegalStateException("QR approval was not confirmed. Refresh orders before retrying."))
            }
            if (_session.value != session) {
                return Result.failure(IllegalStateException("Your session changed. Refresh orders."))
            }
            _orders.update { orders ->
                orders.map { if (it.id == orderId && it.status == OrderStatus.RECEIVED) confirmed else it }
            }
            Result.success(confirmed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: StaffBusyException) {
            return Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not confirm QR approval. Check your connection and refresh orders.", e))
        }
    }

    suspend fun approveManagerOrder(orderId: String): Result<Order> {
        if (_isOffline.value) {
            return Result.failure(IllegalStateException("Cannot approve orders while offline. Server authority required."))
        }
        val current = _orders.value.find { it.id == orderId }
            ?: return Result.failure(IllegalArgumentException("Order $orderId not found."))
        val result = if (current.status == OrderStatus.RECEIVED) {
            updateOrderStatus(orderId, OrderStatus.IN_KITCHEN, reason = "Manager final approval")
        } else {
            Result.success(current)
        }
        if (!isPreview()) return result
        return result.map { updated ->
            val finalized = updated.copy(
                staffReleased = true,
                isRotatingQrApproved = true,
                isAttentionRequired = !updated.paymentState.isAuthoritativeConfirmed &&
                    updated.paymentMethod == PaymentMethod.CASH
            )
            _orders.value = _orders.value.map { if (it.id == orderId) finalized else it }
            finalized
        }
    }

    suspend fun recordCashPayment(orderId: String, staffPin: String, notes: String? = null): Result<Order> {
        if (!_settings.value.allowStaffManualCash) {
            return Result.failure(IllegalStateException("Manual cash settlement is disabled in Settings."))
        }
        if (_isOffline.value) {
            return Result.failure(IllegalStateException("Cannot record financial payment actions while offline. Server authority required."))
        }

        if (!staffPin.matches(Regex("[0-9]{4,6}"))) {
            return Result.failure(IllegalArgumentException("Enter a cash PIN of 4 to 6 digits."))
        }

        val currentOrder = _orders.value.find { it.id == orderId }
            ?: return Result.failure(IllegalArgumentException("Order $orderId not found."))

        if (!isPreview()) {
            val access = liveMenuAccess() ?: return Result.failure(IOException("Connect restaurant owner access first."))
            return try {
                val response = catalogService(access.baseUrl).collectCash(access.token, orderId, mapOf("pin" to staffPin))
                requireCurrentMenuAccess(access)
                // A lost response may be followed by a conflict. Only a fresh server
                // read for the same membership can confirm that cash was collected.
                val confirmed = if (response.code() == 409) {
                    val latest = getOrCreateApiService()?.getCustomerOriginOrders(access.token, access.slug)
                    requireCurrentMenuAccess(access)
                    latest?.takeIf { it.isSuccessful }?.body()?.orders?.singleOrNull { it.id == orderId }?.toOwnerOrder()
                } else response.takeIf { it.isSuccessful }?.body()?.order?.toOwnerOrder()
                if (confirmed == null || confirmed.id != orderId ||
                    confirmed.paymentMethod != PaymentMethod.CASH || confirmed.paymentState != PaymentState.CASH_PAID) {
                    throw IOException(when (response.code()) {
                        401 -> "Check the restaurant PIN."
                        409 -> "Check the order and the restaurant cash PIN in Manage Staff."
                        503 -> "Ask the administrator to configure cash collection."
                        429 -> "Too many PIN attempts. Wait a minute and retry."
                        else -> "Payment was not confirmed. Refresh orders before retrying."
                    })
                }
                orderRevision++
                _orders.update { list -> list.map { if (it.id == orderId) confirmed else it } }
                Result.success(confirmed)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

        // Only the debug preview can settle a sample order without the server.
        val updated = currentOrder.copy(
            paymentState = PaymentState.CASH_PAID,
            paymentMethod = PaymentMethod.CASH,
            staffReleased = true,
            isAttentionRequired = false
        )
        _orders.value = _orders.value.map { if (it.id == orderId) updated else it }
        return Result.success(updated)
    }

    private class StockChange(var confirmed: Boolean) {
        val lock = Mutex()
        var revision = 0L
        var pending = 0
    }

    private val stockChanges = mutableMapOf<String, StockChange>()

    suspend fun toggleMenuItemAvailability(dishId: String, isAvailable: Boolean): Result<MenuItem> {
        val current = _menuItems.value.find { it.id == dishId }
            ?: return Result.failure(IllegalArgumentException("Dish not found."))
        val access = liveMenuAccess()
        if (access == null && !isPreview() && !hasActiveOwnerSession()) {
            return Result.failure(IOException("Connect a verified Owner restaurant session before changing availability."))
        }
        val change = stockChanges.getOrPut(dishId) { StockChange(current.isAvailable) }
        val revision = ++change.revision
        change.pending++
        val updated = current.copy(isAvailable = isAvailable)
        fun showAvailability(available: Boolean) {
            if (access != liveMenuAccess()) return
            _menuItems.update { items -> items.map { if (it.id == dishId) it.copy(isAvailable = available) else it } }
        }
        showAvailability(isAvailable)
        try {
            return change.lock.withLock {
                if (change.revision != revision) return@withLock Result.success(updated)
                if (isPreview() && overrideApiService == null) {
                    change.confirmed = isAvailable
                    return@withLock Result.success(updated)
                }
                val service = getOrCreateApiService() ?: throw IOException("Availability could not be saved.")
                val token = "Bearer ${_session.value.authToken}"
                val response = withBusyRetry {
                    if (change.revision != revision) return@withBusyRetry null
                    if (access != liveMenuAccess()) throw IOException("Restaurant changed.")
                    service.updateCustomerMenuAvailability(token, activeBusinessKey(), dishId, mapOf("available" to isAvailable))
                }
                if (response?.isSuccessful == true) {
                    response.body()?.close()
                    change.confirmed = isAvailable
                } else if (change.revision == revision) {
                    if (access != null || response?.code() != 404 && response?.code() != 405) {
                        throw IOException("Availability could not be saved.")
                    }
                    val legacy = withBusyRetry {
                        if (change.revision != revision) return@withBusyRetry null
                        service.toggleItemAvailability(token, _session.value.restaurantId, dishId, AvailabilityRequest(isAvailable))
                    }
                    if (legacy?.isSuccessful == true) change.confirmed = isAvailable
                    else if (change.revision == revision) throw IOException("Availability could not be saved.")
                }
                Result.success(updated)
            }
        } catch (cancelled: CancellationException) {
            if (change.revision == revision) showAvailability(change.confirmed)
            throw cancelled
        } catch (error: Exception) {
            if (change.revision == revision) showAvailability(change.confirmed)
            return Result.failure(error)
        } finally {
            if (--change.pending == 0 && stockChanges[dishId] === change) stockChanges.remove(dishId)
        }
    }

    private data class MenuAccess(val baseUrl: String, val slug: String, val token: String)

    private fun liveMenuAccess(): MenuAccess? {
        val currentSession = _session.value
        if ((overrideApiService != null && catalogOverride == null) || !hasActiveOwnerSession()) return null
        val slug = activeBusinessKey()
        if (slug != currentSession.restaurantId) return null
        return MenuAccess(_settings.value.serverBaseUrl, slug, "Bearer ${currentSession.authToken}")
    }

    internal suspend fun registerApprovalKey(slug: String, spki: String) {
        val access = liveMenuAccess()?.takeIf { it.slug == slug } ?: throw IOException("Owner session required")
        val response = ApiClient.approvalDevice(access.baseUrl).register(
            access.token, mapOf("businessSlug" to slug, "spki" to spki)
        )
        check(response.code() == 204 && liveMenuAccess() == access)
    }

    internal suspend fun <T> withPhotoApi(slug:String, operation:suspend (
        com.acropin.owner.data.remote.OwnerCatalogApi, String
    ) -> Response<T>):T {
        val access = liveMenuAccess()?.takeIf { it.slug == slug }
            ?: throw IOException("Sign in as this restaurant’s owner.")
        val result = operation(catalogService(access.baseUrl),access.token)
        requireCurrentMenuAccess(access)
        if (!result.isSuccessful) throw IOException(when(result.code()) {
            401 -> "Sign in again to manage restaurant photos."
            403 -> "This action isn't available on your plan."
            409 -> "Check your menu and selected file before retrying."
            else -> "Photo request failed. Retry with the same selection."
        })
        return result.body() ?: throw IOException("No photo response.")
    }

    private fun requireCurrentMenuAccess(access: MenuAccess) {
        if (liveMenuAccess() != access) throw IOException("The active restaurant changed. Open its menu and try again.")
    }

    private fun Response<OwnerCatalog>.menuFor(access: MenuAccess): OwnerCatalog =
        body()?.takeIf { isSuccessful && it.businessSlug == access.slug }
            ?: throw IOException(if (code() == 401 || code() == 403) {
                "Connect this restaurant’s Restro owner access to manage its live menu."
            } else {
                "Could not load this restaurant’s live menu. Try again."
            })

    private fun applyLiveMenu(access: MenuAccess, catalog: OwnerCatalog) {
        requireCurrentMenuAccess(access)
        loadedMenuAccess = access
        loadedMenuCategories = catalog.categories
        _liveMenuCategories.value = catalog.categories.map { it.name }
        _menuItems.value = catalog.products.map { it.toMenuItem(catalog.categories) }
    }

    suspend fun refreshLiveMenu(): Result<Unit> {
        return menuLock.withLock {
            val access = liveMenuAccess()
            if (loadedMenuAccess != access) {
                loadedMenuAccess = access
                loadedMenuCategories = null
                _menuItems.value = emptyList()
                _liveMenuCategories.value = emptyList()
            }
            if (access == null) return@withLock Result.success(Unit)
            try {
                requireCurrentMenuAccess(access)
                val api = catalogService(access.baseUrl)
                val catalog = api.getMenu(access.token, access.slug).menuFor(access)
                applyLiveMenu(access, catalog)
                Result.success(Unit)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    suspend fun replaceMenu(expectedIds: List<String>, rows: List<MenuItem>): Result<Unit> {
        val access = liveMenuAccess()
        return menuLock.withLock {
            try {
                val items = planImport(emptyList(), rows)
                require(items.isNotEmpty() && items.all { it.name.isNotBlank() && it.price > 0 && it.price.isFinite() })
                require(_menuItems.value.map { it.id } == expectedIds) { "Menu changed. Review the replacement again." }
                if (isPreview()) {
                    _menuItems.value = items.map { it.copy(id = UUID.randomUUID().toString()) }
                } else {
                    if (access == null) throw IOException("Connect restaurant owner access first.")
                    requireCurrentMenuAccess(access)
                    val categories = loadedMenuCategories.orEmpty()
                    val products = items.map { item ->
                        val category = categories.firstOrNull { it.name.equals(item.category, true) }
                            ?: categories.firstOrNull { it.id == "all" || it.name.equals("All", true) }
                            ?: throw IOException("No category for ${item.name}. Menu unchanged.")
                        OwnerCatalogDishUpdate(item.name, category.id, item.price, item.description,
                            item.imageUrl.dishImage(), item.isVeg, item.isAvailable, item.prepTimeMinutes)
                    }
                    val response = catalogService(access.baseUrl).replaceMenu(access.token, access.slug,
                        MenuReplacement(expectedIds, products))
                    if (!response.isSuccessful) throw IOException("Replacement failed (${response.code()}). Refresh and review the menu.")
                    applyLiveMenu(access, response.menuFor(access))
                }
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    suspend fun saveImportedDish(item: MenuItem): Result<MenuItem> {
        if (item.id.isEmpty() || isPreview()) return saveMenuItem(item)
        return menuLock.withLock {
            try {
                val access = liveMenuAccess() ?: throw IOException("Connect restaurant owner access first.")
                val response = catalogService(access.baseUrl).fillPhoto(access.token, access.slug, item.id,
                    mapOf("image" to item.imageUrl))
                requireCurrentMenuAccess(access)
                val product = response.body()?.product?.takeIf { response.isSuccessful && it.id == item.id }
                    ?: throw IOException("Could not update the dish photo.")
                Result.success(product.toMenuItem(loadedMenuCategories.orEmpty()).also(::updateMenuState))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    suspend fun saveMenuItem(item: MenuItem): Result<MenuItem> {
        if (item.name.isBlank()) {
            return Result.failure(IllegalArgumentException("Dish title cannot be empty."))
        }
        if (!item.price.isFinite() || item.price <= 0.0) {
            return Result.failure(IllegalArgumentException("Price must be greater than zero."))
        }

        val access = liveMenuAccess()
        if (access != null) return menuLock.withLock {
            try {
                requireCurrentMenuAccess(access)
                val api = catalogService(access.baseUrl)
                val categories = loadedMenuCategories?.takeIf { loadedMenuAccess == access }
                    ?: api.getMenu(access.token, access.slug).menuFor(access).also { applyLiveMenu(access, it) }.categories
                val requestedCategory = item.category.trim()
                val normalizedRequested = requestedCategory.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()
                val categoryId = categories.firstOrNull {
                    val normName = it.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()
                    it.name.equals(requestedCategory, ignoreCase = true) ||
                        it.id.equals(requestedCategory, ignoreCase = true) ||
                        (normalizedRequested.isNotEmpty() && (
                            normName == normalizedRequested ||
                                normName.removeSuffix("s") == normalizedRequested.removeSuffix("s")
                            ))
                }?.id
                    // When a new restaurant only has a single default category (e.g. "All"),
                    // publish into it so CSV/XLSX imports never fail completely.
                    ?: categories.singleOrNull()?.id
                    ?: categories.firstOrNull {
                        it.name.equals("All", ignoreCase = true) || it.id.equals("all", ignoreCase = true)
                    }?.id
                    ?: throw IOException(
                        if (categories.isEmpty()) {
                            "The live QR menu has no categories configured yet. Create a category on the backend first."
                        } else {
                            val available = categories.joinToString(", ") { it.name }
                            "No live category matches '${item.category}'. Available: $available."
                        }
                    )
                val update = OwnerCatalogDishUpdate(
                    item.name, categoryId, item.price, item.description,
                    item.imageUrl.dishImage(), item.isVeg, item.isAvailable, item.prepTimeMinutes
                )
                val response = if (item.id.isBlank()) api.addDish(access.token, access.slug, update)
                    else api.updateDish(access.token, access.slug, item.id, update)
                val product = response.body()?.product?.takeIf { response.isSuccessful }
                    ?: throw IOException("The live menu did not confirm the dish save.")
                requireCurrentMenuAccess(access)
                val saved = product.toMenuItem(categories)
                updateMenuState(saved)
                Result.success(saved)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

        if (!isPreview()) {
            return Result.failure(IOException("Connect a verified Owner restaurant session before saving menu items."))
        }

        val finalItem = if (item.id.isBlank()) item.copy(id = "m_${UUID.randomUUID().toString().take(6)}") else item

        // Preview edits remain local. Never send an unauthenticated write.
        updateMenuState(finalItem)
        return Result.success(finalItem)
    }

    private fun updateMenuState(saved: MenuItem) {
        val exists = _menuItems.value.any { it.id == saved.id }
        _menuItems.value = if (exists) {
            _menuItems.value.map { if (it.id == saved.id) saved else it }
        } else {
            listOf(saved) + _menuItems.value
        }
    }

    suspend fun deleteMenuItem(dishId: String): Result<Unit> {
        val access = liveMenuAccess()
        if (access != null) return menuLock.withLock {
            try {
                requireCurrentMenuAccess(access)
                val response = catalogService(access.baseUrl).deleteDish(access.token, access.slug, dishId)
                if (!response.isSuccessful) throw IOException("The dish could not be removed from the live menu.")
                requireCurrentMenuAccess(access)
                _menuItems.update { items -> items.filterNot { it.id == dishId } }
                Result.success(Unit)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
        if (!isPreview()) {
            return Result.failure(IOException("Connect a verified Owner restaurant session before deleting menu items."))
        }
        // Preview edits remain local. Never send an unauthenticated write.
        _menuItems.value = _menuItems.value.filterNot { it.id == dishId }
        return Result.success(Unit)
    }

    private fun generateOpaqueTableToken(): String {
        val bytes = ByteArray(12)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "tbl_$hex"
    }

    private fun activeBusinessKey(): String =
        _settings.value.businessSlug.trim().ifEmpty { _settings.value.restaurantId }

    private fun createDiningTableRecord(
        tableNumber: String,
        zone: String,
        capacity: Int,
        lastScannedAt: Long? = System.currentTimeMillis(),
        tokenOverride: String? = null
    ): DiningTable {
        val token = tokenOverride?.takeIf { it.isNotBlank() } ?: generateOpaqueTableToken()
        val payload = StorefrontThemeCatalog.buildTableQrUrl(
            serverBaseUrl = _settings.value.serverBaseUrl,
            businessKey = activeBusinessKey(),
            tableToken = token
        )
        return DiningTable(
            tableNumber = tableNumber,
            zone = zone,
            capacity = capacity,
            qrPayload = payload,
            isAssigned = true,
            lastScannedAt = lastScannedAt,
            tableToken = token,
            tokenRotatedAt = System.currentTimeMillis()
        )
    }

    suspend fun refreshTables(): Result<Unit> = tableLock.withLock {
        val access = liveMenuAccess() ?: return@withLock Result.success(Unit)
        try {
            val response = catalogService(access.baseUrl).tables(access.token, access.slug)
            requireCurrentMenuAccess(access)
            if (response.code() == 401 || response.code() == 403) _tables.value = emptyList()
            val body = response.body()?.takeIf { response.isSuccessful && it.businessSlug == access.slug }
                ?: throw IOException("Could not load the restaurant tables.")
            _tables.value = body.tables.map { it.toTable(access.baseUrl, access.slug) }.distinctBy { it.tableNumber }
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun setTableActive(table: DiningTable, active: Boolean): Result<Unit> = tableLock.withLock {
        try {
            val updated = if (isPreview()) table.copy(active = active) else {
                val access = liveMenuAccess() ?: throw IOException("Connect restaurant owner access first.")
                val id = table.serverId ?: throw IOException("Refresh tables first.")
                val response = catalogService(access.baseUrl).setTableActive(access.token, access.slug, id,
                    mapOf("active" to active))
                requireCurrentMenuAccess(access)
                response.body()?.takeIf { response.isSuccessful && it.businessSlug == access.slug }
                    ?.table?.toTable(access.baseUrl, access.slug)
                    ?.takeIf { it.serverId == id && it.tableToken == table.tableToken && it.active == active }
                    ?: throw IOException("Could not confirm table status. Refresh tables.")
            }
            _tables.update { list -> list.map { if (it.tableToken == table.tableToken) updated else it } }
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun createTable(tableNumber: String, zone: String, capacity: Int): Result<DiningTable> {
        if (isPreview()) return Result.success(saveTable(tableNumber, zone, capacity))
        return writeTable(tableNumber.trim(), TableCreation(tableNumber.trim(), zone.trim(), capacity))
    }

    private suspend fun writeTable(number: String, creation: TableCreation?): Result<DiningTable> {
        val access = liveMenuAccess() ?: return Result.failure(IOException("Connect restaurant owner access first."))
        if (!tableLock.tryLock()) return Result.failure(IOException("Tables are updating. Try again."))
        try {
            val existing = _tables.value.firstOrNull { it.tableNumber.equals(number, ignoreCase = true) }
            val api = catalogService(access.baseUrl)
            val response = if (creation != null) api.addTable(access.token, access.slug, creation)
                else api.rotate(access.token, access.slug, existing?.serverId ?: throw IOException("Refresh tables first."))
            requireCurrentMenuAccess(access)
            val result = response.body()?.takeIf { response.isSuccessful && it.businessSlug == access.slug }
                ?: throw IOException("Table change was not confirmed. Refresh tables before retrying.")
            val table = result.table.toTable(access.baseUrl, access.slug)
            if (table.tableNumber != number || (creation == null &&
                (existing?.serverId != table.serverId || existing?.tableToken == table.tableToken))) {
                throw IOException("The server returned a different table or an unchanged QR.")
            }
            _tables.update { old -> old.filterNot { it.tableNumber.equals(number, ignoreCase = true) } + table }
            return Result.success(table)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return Result.failure(error)
        } finally {
            tableLock.unlock()
        }
    }

    fun saveTable(tableNumber: String, zone: String, capacity: Int): DiningTable {
        check(isPreview()) { "Live tables must be saved through the restaurant server." }
        val newTable = createDiningTableRecord(
            tableNumber = tableNumber,
            zone = zone,
            capacity = capacity
        )

        val existing = _tables.value.any { it.tableNumber.equals(tableNumber, ignoreCase = true) }
        _tables.value = if (existing) {
            _tables.value.map { if (it.tableNumber.equals(tableNumber, ignoreCase = true)) newTable else it }
        } else {
            _tables.value + newTable
        }
        return newTable
    }

    suspend fun rotateTableQrToken(tableNumber: String): Result<DiningTable> {
        val existing = _tables.value.firstOrNull { it.tableNumber.equals(tableNumber, ignoreCase = true) }
            ?: return Result.failure(IllegalArgumentException("Table $tableNumber not found."))

        if (!isPreview()) return writeTable(existing.tableNumber, null)
        val resolvedToken = generateOpaqueTableToken()
        val finalPayload = StorefrontThemeCatalog.buildTableQrUrl(
            serverBaseUrl = _settings.value.serverBaseUrl,
            businessKey = activeBusinessKey(),
            tableToken = resolvedToken
        )
        val rotated = existing.copy(
            tableToken = resolvedToken,
            qrPayload = finalPayload,
            tokenRotatedAt = System.currentTimeMillis()
        )
        _tables.value = _tables.value.map {
            if (it.tableNumber.equals(tableNumber, ignoreCase = true)) rotated else it
        }
        return Result.success(rotated)
    }

    fun addStaffMember(name: String, role: String, pin: String): Result<StaffMember> {
        if (!isPreview()) return Result.failure(IllegalStateException(
            "Production staff access is managed through server-issued Waiter and Kitchen invitations. Local staff PIN records are preview-only."
        ))
        val cleanName = name.trim()
        val cleanRole = role.trim().ifEmpty { "Floor Staff" }
        val cleanPin = pin.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Staff name cannot be empty."))
        }
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter a 4-digit numeric staff PIN."))
        }
        val created = StaffMember(
            id = "stf_${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            role = cleanRole,
            pin = cleanPin,
            isActive = true
        )
        val updated = _staffMembers.value + created
        _staffMembers.value = updated
        preferencesStore?.saveStaffMembers(updated)
        return Result.success(created)
    }

    fun toggleStaffActive(staffId: String): Result<StaffMember> {
        if (!isPreview()) return Result.failure(IllegalStateException(
            "Staff membership activation must be changed through the server invitation and revocation API."
        ))
        val target = _staffMembers.value.find { it.id == staffId }
            ?: return Result.failure(IllegalArgumentException("Staff member not found."))
        val updatedMember = target.copy(isActive = !target.isActive)
        val updatedList = _staffMembers.value.map { if (it.id == staffId) updatedMember else it }
        _staffMembers.value = updatedList
        preferencesStore?.saveStaffMembers(updatedList)
        return Result.success(updatedMember)
    }

    fun removeStaffMember(staffId: String): Result<Unit> {
        if (!isPreview()) return Result.failure(IllegalStateException(
            "Staff removal must revoke the server membership and active session. Local-only removal is disabled."
        ))
        val exists = _staffMembers.value.any { it.id == staffId }
        if (!exists) {
            return Result.failure(IllegalArgumentException("Staff member not found."))
        }
        val updatedList = _staffMembers.value.filterNot { it.id == staffId }
        _staffMembers.value = updatedList
        preferencesStore?.saveStaffMembers(updatedList)
        return Result.success(Unit)
    }

    fun updateSettings(newSettings: RestaurantSettings) {
        val current = _settings.value
        val activeSession = _session.value
        val activeOwnerToken = !isPreview() && hasActiveOwnerSession()
        if (activeOwnerToken && (newSettings.businessSlug.trim().ifEmpty { newSettings.restaurantId.trim() } != activeSession.restaurantId ||
                newSettings.serverBaseUrl.trimEnd('/') != current.serverBaseUrl.trimEnd('/'))) {
            _statusMessage.value = "Restaurant access can only change through a verified Owner membership."
            return
        }
        val previousSlug = current.businessSlug.trim().lowercase(Locale.US)
        val cleanSlug = newSettings.businessSlug.trim().lowercase(Locale.US)
        val resolvedTenantId = cleanSlug.ifEmpty {
            newSettings.restaurantId.trim().ifEmpty { "rest_acropin_01" }
        }
        val switchedTenant = current.serverBaseUrl.trimEnd('/') != newSettings.serverBaseUrl.trimEnd('/') ||
            current.restaurantId != resolvedTenantId
        val restored = if (switchedTenant) {
            preferencesStore?.let { it.loadCashfreeCredentials(it.credentialsScope(newSettings.copy(restaurantId = resolvedTenantId))) }
                ?: CashfreeCredentials()
        } else null
        if (restored != null) _cashfreeCredentials.value = restored
        val normalized = newSettings.copy(
            restaurantId = resolvedTenantId,
            cashfreePanNumber = if (switchedTenant) "" else newSettings.cashfreePanNumber,
            cashfreeGstin = if (switchedTenant) "" else newSettings.cashfreeGstin,
            cashfreeBankAccountNumber = if (switchedTenant) "" else newSettings.cashfreeBankAccountNumber,
            cashfreeIfscCode = if (switchedTenant) "" else newSettings.cashfreeIfscCode,
            cashfreeUpiId = if (switchedTenant) "" else newSettings.cashfreeUpiId,
            cashfreeLegalName = if (switchedTenant) newSettings.ownerName else newSettings.cashfreeLegalName,
            cashfreeAccountType = if (switchedTenant) "BUSINESS" else newSettings.cashfreeAccountType,
            cashfreeClientIdMasked = restored?.let { maskSecretIdentifier(it.clientId) } ?: newSettings.cashfreeClientIdMasked,
            cashfreeEnvironment = restored?.environment ?: newSettings.cashfreeEnvironment,
            cashfreeCredentialsConfigured = restored?.hasCredentials ?: newSettings.cashfreeCredentialsConfigured,
            businessSlug = cleanSlug,
            cashfreeKycStatus = if (switchedTenant) {
                if (current.cashfreeKycStatus == "VERIFIED") "PENDING_VERIFICATION" else "NOT_SUBMITTED"
            } else {
                newSettings.cashfreeKycStatus
            },
            cashfreeKycVerifiedAt = if (switchedTenant) null else newSettings.cashfreeKycVerifiedAt,
            cashfreeKycMessage = if (switchedTenant) {
                "Switched restaurant tenant. Verify Cashfree & bank KYC for this venue."
            } else {
                newSettings.cashfreeKycMessage
            }
        )
        _settings.value = normalized
        _easySetupCompleted.value = normalized.easySetupCompleted
        if (_session.value.restaurantId != resolvedTenantId) {
            val updatedSession = _session.value.copy(restaurantId = resolvedTenantId)
            _session.value = updatedSession
            preferencesStore?.saveSession(updatedSession)
        }
        if (isPreview()) refreshTableQrUrls()
        else if (current.restaurantId != resolvedTenantId || current.serverBaseUrl != normalized.serverBaseUrl ||
            previousSlug != cleanSlug) {
            clearRestaurantData()
            restoreOffers()
        }
        updateApiService(normalized.serverBaseUrl)
        preferencesStore?.saveSettings(normalized)
    }

    private fun refreshTableQrUrls() {
        val currentTables = _tables.value
        if (currentTables.isEmpty()) return
        val businessKey = activeBusinessKey()
        val baseUrl = _settings.value.serverBaseUrl
        _tables.value = currentTables.map { table ->
            val token = table.tableToken.ifBlank { generateOpaqueTableToken() }
            table.copy(
                tableToken = token,
                qrPayload = StorefrontThemeCatalog.buildTableQrUrl(
                    serverBaseUrl = baseUrl,
                    businessKey = businessKey,
                    tableToken = token
                )
            )
        }
    }

    private fun generateUniqueTenantId(cleanName: String): String {
        val base = java.text.Normalizer.normalize(cleanName, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(28)
            .trim('-')
            .ifEmpty { "store" }
        val existingSlug = _settings.value.businessSlug.trim().lowercase(Locale.US)
        if (existingSlug.startsWith("$base-") && existingSlug.length >= base.length + 5) {
            return existingSlug
        }
        val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
        val suffix = buildString(4) {
            repeat(4) {
                append(alphabet[secureRandom.nextInt(alphabet.length)])
            }
        }
        return "$base-$suffix"
    }

    fun markEasySetupCompleted(completed: Boolean) {
        _easySetupCompleted.value = completed
        updateSettings(_settings.value.copy(easySetupCompleted = completed))
    }

    suspend fun persistEasySetupCompleted(completed: Boolean) {
        markEasySetupCompleted(completed)
        easySetupDao?.upsertState(
            EasySetupStateEntity(
                id = 1,
                isCompleted = completed,
                completedAtMillis = if (completed) System.currentTimeMillis() else null,
                activeTenantSlug = _settings.value.businessSlug
            )
        )
    }

    private fun isValidLogoInput(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        val parsed = runCatching { URI.create(trimmed) }.getOrNull() ?: return false
        return when (parsed.scheme?.lowercase(Locale.US)) {
            "https" -> !parsed.host.isNullOrBlank()
            "file", "content" -> !parsed.path.isNullOrBlank()
            else -> false
        }
    }

    fun saveEasySetupVenue(
        businessSlug: String = "",
        ownerName: String = _settings.value.ownerName,
        restaurantName: String,
        restaurantAddress: String = _settings.value.restaurantAddress,
        tagline: String = _settings.value.tagline,
        showTagline: Boolean = _settings.value.showTagline,
        themeId: String = _settings.value.themeId,
        logoUrl: String = _settings.value.logoUrl,
        venueType: String,
        currencySymbol: String,
        serverBaseUrl: String,
        ownerToken: String = ""
    ): Result<RestaurantSettings> {
        val cleanName = restaurantName.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your restaurant name."))
        }
        val explicitSlug = businessSlug.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        val derivedSlug = if (businessSlug.trim().isNotEmpty()) {
            if (explicitSlug.length < 2) {
                return Result.failure(IllegalArgumentException("Enter a valid tenant slug (at least 2 letters or numbers)."))
            }
            explicitSlug
        } else {
            generateUniqueTenantId(cleanName)
        }
        val cleanServerUrl = serverBaseUrl.trim().trimEnd('/')
        if (!cleanServerUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Server URL must start with https://."))
        }
        val cleanLogoUrl = logoUrl.trim()
        if (!isValidLogoInput(cleanLogoUrl)) {
            return Result.failure(IllegalArgumentException("Logo URL must start with https:// or be selected from photos."))
        }
        if (ownerToken.trim().isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Owner access tokens are issued only by the verified server. Manual tokens are not accepted."))
        }
        val normalizedTheme = themeId.trim().lowercase(Locale.US)
        val resolvedThemeId = if (StorefrontThemeCatalog.isAllowedThemeId(normalizedTheme)) {
            normalizedTheme
        } else {
            _settings.value.themeId
        }
        val cleanOwnerName = ownerName.trim()
        val cleanAddress = restaurantAddress.trim()
        val resolvedCurrency = if (currencySymbol.trim() == "$") "$" else "₹"
        val resolvedTenantSlug = _session.value.restaurantId.takeIf { !isPreview() && hasActiveOwnerSession() } ?: derivedSlug
        val updated = _settings.value.copy(
            restaurantId = resolvedTenantSlug,
            businessSlug = resolvedTenantSlug,
            ownerName = cleanOwnerName,
            name = cleanName,
            restaurantAddress = cleanAddress,
            tagline = tagline.trim(),
            showTagline = showTagline,
            themeId = resolvedThemeId,
            logoUrl = cleanLogoUrl,
            customMenuBackgroundEnabled = resolvedThemeId == "custom-background",
            venueType = venueType.trim().ifEmpty { "Restaurant" },
            currencySymbol = resolvedCurrency,
            serverBaseUrl = cleanServerUrl,
            cashfreeLegalName = _settings.value.cashfreeLegalName.ifBlank { cleanOwnerName }
        )
        updateSettings(updated)
        return Result.success(_settings.value)
    }

    fun getSalesSummary(): SalesSummary {
        val allOrders = _orders.value
        val confirmedRev = allOrders
            .filter { it.paymentState.isAuthoritativeConfirmed && it.status != OrderStatus.CANCELLED }
            .sumOf { it.totalAmount }

        val pendingRev = allOrders
            .filter { !it.paymentState.isAuthoritativeConfirmed && it.status != OrderStatus.CANCELLED }
            .sumOf { it.totalAmount }

        val completedCount = allOrders.count { it.status == OrderStatus.COMPLETED }
        val activeTables = allOrders
            .filter { it.status != OrderStatus.COMPLETED && it.status != OrderStatus.CANCELLED }
            .map { it.tableNumber }
            .distinct()
            .count()

        val avgVal = if (allOrders.isNotEmpty()) (confirmedRev + pendingRev) / allOrders.size else 0.0

        return SalesSummary(
            confirmedRevenue = confirmedRev,
            pendingRevenue = pendingRev,
            totalOrdersCount = allOrders.size,
            completedOrdersCount = completedCount,
            activeTablesCount = activeTables,
            averageOrderValue = avgVal
        )
    }

    fun logout(): List<String> {
        val current = _session.value
        val tokens = (current.availableRestaurants.map { it.sessionToken } + current.authToken)
            .filter { it.matches(Regex("[a-fA-F0-9]{64}")) }.distinct()
        val updated = current.copy(
            ownerEmail = "",
            restaurantId = "",
            role = "",
            authToken = "",
            isLoggedIn = false,
            displayName = "",
            photoUrl = "",
            authProvider = "LOCAL",
            signedInAtMillis = 0L,
            tokenExpiresAtMillis = 0L,
            explicitlySignedOut = true,
            availableRestaurants = emptyList()
        )
        clearRestaurantData()
        previewMode = false
        _session.value = updated
        _settings.value = _settings.value.withoutMerchantData().copy(
            restaurantId = "", businessSlug = "", name = "", restaurantAddress = "", easySetupCompleted = false
        )
        _easySetupCompleted.value = false
        preferencesStore?.saveSession(updated)
        preferencesStore?.saveSettings(_settings.value)
        return tokens
    }

    fun updateOffersSettings(updated: OffersDiscountSettings) {
        val normalized = updated.copy(
            happyHourLabel = updated.happyHourLabel.trim().ifEmpty { "4 PM – 7 PM · Daily" },
            happyHourDiscountPercent = updated.happyHourDiscountPercent.coerceIn(1.0, 90.0),
            welcomeLoyaltyPoints = updated.welcomeLoyaltyPoints.coerceIn(0, 5000),
            googleReviewUrl = updated.googleReviewUrl.trim()
        )
        _offersSettings.value = normalized
        offerScope()?.let { preferencesStore?.saveOffersSettings(normalized, it) }
    }

    fun saveOffer(offer: RestaurantOffer): Result<RestaurantOffer> {
        val normalizedCode = OfferValidationHelper.normalizeCode(offer.promoCode)
        val targetId = offer.id.ifBlank { "offer_${UUID.randomUUID().toString().take(8)}" }
        val candidate = offer.copy(
            id = targetId,
            title = offer.title.trim(),
            promoCode = normalizedCode,
            minOrderAmount = offer.minOrderAmount.coerceAtLeast(0.0),
            maxDiscountCap = offer.maxDiscountCap.coerceAtLeast(0.0),
            description = offer.description.trim()
        )
        val current = _offersSettings.value
        val updatedList = if (current.offers.any { it.id == targetId }) {
            current.offers.map { if (it.id == targetId) candidate else it }
        } else {
            listOf(candidate) + current.offers
        }
        val validation = OfferValidationHelper.validateOffers(
            offers = updatedList,
            welcomeLoyaltyPoints = current.welcomeLoyaltyPoints,
            googleReviewUrl = current.googleReviewUrl,
            currencySymbol = _settings.value.currencySymbol
        )
        if (!validation.isValid) {
            return Result.failure(
                IllegalArgumentException(validation.firstErrorMessage ?: "Check offer details.")
            )
        }
        updateOffersSettings(current.copy(offers = updatedList))
        return Result.success(candidate)
    }

    fun toggleOfferActive(offerId: String): OffersDiscountSettings {
        val current = _offersSettings.value
        val updated = current.copy(
            offers = current.offers.map { offer ->
                if (offer.id == offerId) offer.copy(isActive = !offer.isActive) else offer
            }
        )
        updateOffersSettings(updated)
        return updated
    }

    fun deleteOffer(offerId: String): OffersDiscountSettings {
        val current = _offersSettings.value
        val updated = current.copy(
            offers = current.offers.filterNot { it.id == offerId }
        )
        updateOffersSettings(updated)
        return updated
    }

    fun discardPhoneOnlyOffer(offerId: String): OffersDiscountSettings {
        val current = _offersSettings.value
        val updated = current.copy(
            phoneOnlyOffers = current.phoneOnlyOffers.filterNot { it.id == offerId }
        )
        updateOffersSettings(updated)
        return updated
    }

    private fun extractServerErrorMessage(rawErrorBody: String?): String? {
        val raw = rawErrorBody?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching {
            val json = JSONObject(raw)
            json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun parseRemoteOfferType(rawType: String?): OfferDiscountType {
        return when (rawType?.trim()?.lowercase(Locale.US)) {
            "fixed", "flat", "flat_amount", "amount", "rupees" -> OfferDiscountType.FLAT_AMOUNT
            else -> OfferDiscountType.PERCENTAGE
        }
    }

    private fun mapDiscountsResponseToSettings(
        body: BusinessDiscountsResponseDto?,
        fallbackOffers: List<RestaurantOffer>,
        fallbackPoints: Int,
        fallbackReviewUrl: String,
        fallbackHiddenReviews: List<com.acropin.owner.data.model.HiddenReviewOffer>,
        preservedPhoneOnlyOffers: List<RestaurantOffer>,
        migrateLegacyLocalOffers: Boolean
    ): OffersDiscountSettings {
        val current = _offersSettings.value
        val localById = (current.offers + current.phoneOnlyOffers + fallbackOffers)
            .associateBy { it.id }

        val nested = body?.discountConfig ?: body?.discounts
        val remoteOffers = body?.offers ?: nested?.offers

        val hiddenReviews = if (remoteOffers != null) {
            remoteOffers.mapNotNull { dto ->
                val rawType = dto.type?.trim()?.lowercase(Locale.US).orEmpty()
                if (!rawType.contains("review")) return@mapNotNull null
                com.acropin.owner.data.model.HiddenReviewOffer(
                    id = dto.id,
                    title = dto.title,
                    code = dto.code,
                    type = dto.type,
                    value = dto.value,
                    minSubtotal = dto.minSubtotal,
                    memberOnly = dto.memberOnly,
                    description = dto.description,
                    enabled = dto.enabled
                )
            }
        } else {
            fallbackHiddenReviews
        }

        val mappedOffers = remoteOffers?.mapNotNull { dto ->
            val rawType = dto.type?.trim()?.lowercase(Locale.US).orEmpty()
            // Keep review-type entries hidden in UI while preserving them in hiddenReviewOffers for PUT
            if (rawType.contains("review")) return@mapNotNull null
            val discountType = parseRemoteOfferType(dto.type)
            val cleanCode = OfferValidationHelper.normalizeCode(dto.code.orEmpty())
            val resolvedValue = (dto.value ?: 0.0).coerceAtLeast(0.0)
            val resolvedId = dto.id?.takeIf { it.isNotBlank() } ?: "offer_${UUID.randomUUID().toString().take(8)}"
            val localMatch = localById[resolvedId]
            RestaurantOffer(
                id = resolvedId,
                title = dto.title.orEmpty().trim(),
                promoCode = cleanCode,
                discountType = discountType,
                discountValue = resolvedValue,
                minOrderAmount = (dto.minSubtotal ?: 0.0).coerceAtLeast(0.0),
                maxDiscountCap = localMatch?.maxDiscountCap ?: 0.0,
                isActive = dto.enabled ?: true,
                autoApply = localMatch?.autoApply ?: false,
                description = dto.description.orEmpty().trim(),
                memberOnly = dto.memberOnly ?: false
            )
        } ?: fallbackOffers

        val serverIds = mappedOffers.map { it.id }.toSet()
        val serverCodes = mappedOffers.map { OfferValidationHelper.normalizeCode(it.promoCode) }
            .filter { it.isNotEmpty() }
            .toSet()

        val migratedLegacy = if (migrateLegacyLocalOffers) {
            current.offers.filter { local ->
                val normCode = OfferValidationHelper.normalizeCode(local.promoCode)
                local.id !in serverIds && (normCode.isEmpty() || normCode !in serverCodes)
            }
        } else {
            emptyList()
        }

        val mergedPhoneOnly = (preservedPhoneOnlyOffers + migratedLegacy)
            .filter { local ->
                val normCode = OfferValidationHelper.normalizeCode(local.promoCode)
                local.id !in serverIds && (normCode.isEmpty() || normCode !in serverCodes)
            }
            .distinctBy { it.id }

        val resolvedPoints = (body?.welcomeLoyaltyPoints
            ?: nested?.welcomeLoyaltyPoints
            ?: fallbackPoints).coerceIn(0, 5000)

        val resolvedReviewUrl = (body?.googleReviewUrl
            ?: body?.reviewUrl
            ?: body?.business?.googleReviewUrl
            ?: body?.business?.reviewUrl
            ?: nested?.googleReviewUrl
            ?: nested?.reviewUrl
            ?: fallbackReviewUrl).trim()

        return current.copy(
            welcomeLoyaltyPoints = resolvedPoints,
            googleReviewUrl = resolvedReviewUrl,
            offers = mappedOffers,
            phoneOnlyOffers = mergedPhoneOnly,
            hiddenReviewOffers = hiddenReviews,
            hasServerSynced = true
        )
    }

    suspend fun fetchBusinessDiscounts(slugOverride: String? = null): Result<OffersDiscountSettings> {
        val cleanSlug = (slugOverride ?: _settings.value.businessSlug)
            .trim()
            .ifEmpty { _settings.value.restaurantId.trim() }
        if (cleanSlug.isEmpty()) {
            return Result.failure(IllegalArgumentException("Set up your restaurant details before loading offers."))
        }
        val baseUrl = _settings.value.serverBaseUrl.trim()
        if (!baseUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(MenuThemeApiException(-2, "Server URL must use HTTPS."))
        }
        val token = _session.value.authToken.trim()
        if (!hasActiveOwnerSession() || token.isEmpty()) {
            return Result.failure(MenuThemeApiException(401, "Sign in as the owner to load offers."))
        }
        val service = getOrCreateApiService()
            ?: return Result.failure(MenuThemeApiException(-1, "Connection unavailable. Check your server URL."))

        return try {
            val revision = ++discountRevision
            val response = service.getBusinessDiscounts(
                token = "Bearer $token",
                tenantId = _session.value.restaurantId,
                slug = cleanSlug
            )
            if (revision != discountRevision) {
                return Result.failure(IOException("Restaurant or offers changed. Reload before continuing."))
            }
            if (response.isSuccessful) {
                val current = _offersSettings.value
                val updated = mapDiscountsResponseToSettings(
                    body = response.body(),
                    fallbackOffers = current.offers,
                    fallbackPoints = current.welcomeLoyaltyPoints,
                    fallbackReviewUrl = current.googleReviewUrl,
                    fallbackHiddenReviews = current.hiddenReviewOffers,
                    preservedPhoneOnlyOffers = current.phoneOnlyOffers,
                    migrateLegacyLocalOffers = !current.hasServerSynced
                )
                discountsLoadedForSession = true
                updateOffersSettings(updated)
                Result.success(updated)
            } else {
                val serverMsg = extractServerErrorMessage(response.errorBody()?.string())
                val msg = serverMsg ?: when (response.code()) {
                    401 -> "Your owner sign-in expired. Sign in again to load offers."
                    403 -> "You don't have permission to view offers for this restaurant."
                    404 -> "Could not find this restaurant on the server."
                    else -> "Could not load offers right now (HTTP ${response.code()})."
                }
                Result.failure(MenuThemeApiException(response.code(), msg))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(MenuThemeApiException(-1, "You're offline. Showing saved offers on this device.", isOffline = true))
        } catch (_: Exception) {
            Result.failure(MenuThemeApiException(-1, "Could not load offers right now. Please try again."))
        }
    }

    suspend fun saveBusinessDiscounts(
        offers: List<RestaurantOffer>,
        welcomeLoyaltyPoints: Int,
        googleReviewUrl: String,
        slugOverride: String? = null,
        phoneOnlyOffersOverride: List<RestaurantOffer>? = null
    ): Result<OffersDiscountSettings> {
        val current = _offersSettings.value
        val normalizedOffers = offers.map { offer ->
            val targetId = offer.id.ifBlank { "offer_${UUID.randomUUID().toString().take(8)}" }
            offer.copy(
                id = targetId,
                title = offer.title.trim(),
                promoCode = OfferValidationHelper.normalizeCode(offer.promoCode),
                minOrderAmount = offer.minOrderAmount.coerceAtLeast(0.0),
                maxDiscountCap = offer.maxDiscountCap.coerceAtLeast(0.0),
                description = offer.description.trim()
            )
        }
        val cleanPoints = welcomeLoyaltyPoints.coerceIn(0, 5000)
        val cleanReviewUrl = googleReviewUrl.trim()

        val validation = OfferValidationHelper.validateOffers(
            offers = normalizedOffers,
            welcomeLoyaltyPoints = welcomeLoyaltyPoints,
            googleReviewUrl = cleanReviewUrl,
            currencySymbol = _settings.value.currencySymbol
        )
        if (!validation.isValid) {
            return Result.failure(
                IllegalArgumentException(validation.firstErrorMessage ?: "Fix the highlighted offer fields before saving.")
            )
        }

        val cleanSlug = (slugOverride ?: _settings.value.businessSlug)
            .trim()
            .ifEmpty { _settings.value.restaurantId.trim() }
        if (cleanSlug.isEmpty()) {
            return Result.failure(IllegalArgumentException("Save your restaurant details before saving offers."))
        }
        val baseUrl = _settings.value.serverBaseUrl.trim()
        if (!baseUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(MenuThemeApiException(-2, "Server URL must use HTTPS."))
        }
        val token = _session.value.authToken.trim()
        if (!hasActiveOwnerSession() || token.isEmpty()) {
            return Result.failure(MenuThemeApiException(401, "Sign in as the owner before saving offers."))
        }
        if (!discountsLoadedForSession) {
            return Result.failure(IllegalStateException("Load your latest offers from the server before saving."))
        }
        val service = getOrCreateApiService()
            ?: return Result.failure(MenuThemeApiException(-1, "Connection unavailable. Check your server URL."))

        val editableDtos = normalizedOffers.map { offer ->
            DiscountOfferDto(
                id = offer.id,
                title = offer.title,
                code = offer.promoCode,
                type = if (offer.discountType == OfferDiscountType.FLAT_AMOUNT) "fixed" else "percent",
                value = offer.discountValue,
                minSubtotal = offer.minOrderAmount,
                memberOnly = offer.memberOnly,
                description = offer.description,
                enabled = offer.isActive
            )
        }
        // Round-trip hidden review-type offers back unchanged so PUT never deletes them
        val hiddenReviewDtos = current.hiddenReviewOffers.map { review ->
            DiscountOfferDto(
                id = review.id,
                title = review.title,
                code = review.code,
                type = review.type,
                value = review.value,
                minSubtotal = review.minSubtotal,
                memberOnly = review.memberOnly,
                description = review.description,
                enabled = review.enabled
            )
        }
        val requestPayload = UpdateBusinessDiscountsRequestDto(
            offers = editableDtos + hiddenReviewDtos,
            welcomeLoyaltyPoints = cleanPoints,
            googleReviewUrl = cleanReviewUrl
        )

        return try {
            val revision = ++discountRevision
            val response = service.updateBusinessDiscounts(
                token = "Bearer $token",
                tenantId = _session.value.restaurantId,
                slug = cleanSlug,
                request = requestPayload
            )
            if (revision != discountRevision) {
                return Result.failure(IOException("Restaurant or offers changed. Reload before continuing."))
            }
            if (response.isSuccessful) {
                val updated = mapDiscountsResponseToSettings(
                    body = response.body(),
                    fallbackOffers = normalizedOffers,
                    fallbackPoints = cleanPoints,
                    fallbackReviewUrl = cleanReviewUrl,
                    fallbackHiddenReviews = current.hiddenReviewOffers,
                    preservedPhoneOnlyOffers = phoneOnlyOffersOverride ?: current.phoneOnlyOffers,
                    migrateLegacyLocalOffers = false
                )
                discountsLoadedForSession = true
                updateOffersSettings(updated)
                Result.success(updated)
            } else {
                val serverMsg = extractServerErrorMessage(response.errorBody()?.string())
                val msg = serverMsg ?: when (response.code()) {
                    400, 409 -> "Please check your offer codes and amounts — the server rejected the update."
                    401 -> "Your owner sign-in expired. Sign in again to save offers."
                    403 -> "You don't have permission to update offers for this restaurant."
                    429 -> "Too many saves in a row. Please wait a moment and try again."
                    else -> "Could not save offers (server error ${response.code()}). Please try again."
                }
                Result.failure(MenuThemeApiException(response.code(), msg))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(
                MenuThemeApiException(
                    -1,
                    "No internet connection. Your offers could not be sent to the guest menu yet.",
                    isOffline = true
                )
            )
        } catch (_: Exception) {
            Result.failure(MenuThemeApiException(-1, "Could not save offers right now. Please try again."))
        }
    }

    private fun remoteHttpsOrNull(raw: String): String? {
        val trimmed = raw.trim()
        return trimmed.takeIf { it.startsWith("https://", ignoreCase = true) }
    }

    private fun buildBrandingUpdateRequest(
        settings: RestaurantSettings,
        themeIdOverride: String? = null
    ): BrandingUpdateRequest {
        val targetThemeId = (themeIdOverride ?: settings.themeId).trim().lowercase(Locale.US)
        return BrandingUpdateRequest(
            themeId = targetThemeId,
            businessName = settings.name.trim().ifEmpty { null },
            tagline = settings.tagline.trim(),
            showTagline = settings.showTagline,
            logoUrl = remoteHttpsOrNull(settings.logoUrl),
            customHeaderImage = remoteHttpsOrNull(settings.customHeaderImage),
            customBackgroundImage = remoteHttpsOrNull(settings.customMenuBackgroundImageUri)
        )
    }

    suspend fun fetchMenuTheme(slug: String): Result<String> {
        val cleanSlug = slug.trim()
        if (cleanSlug.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select a restaurant venue to sync the current theme."))
        }
        val baseUrl = _settings.value.serverBaseUrl.trim()
        if (!baseUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(MenuThemeApiException(-2, "Server URL must use HTTPS."))
        }
        val service = getOrCreateApiService()
            ?: return Result.failure(MenuThemeApiException(-1, "API client unavailable. Check server URL."))

        return try {
            val restaurant = restaurantRevision
            val response = service.getBusinessProfile(cleanSlug)
            if (restaurant != restaurantRevision) throw IOException("Restaurant changed.")
            if (response.isSuccessful) {
                val remote = response.body()?.business
                val remoteTheme = remote?.themeId?.trim()?.lowercase(Locale.US).orEmpty()
                val current = _settings.value
                val updated = current.copy(
                    businessSlug = cleanSlug,
                    themeId = if (remoteTheme.isNotEmpty() && StorefrontThemeCatalog.isAllowedThemeId(remoteTheme)) {
                        remoteTheme
                    } else {
                        current.themeId
                    },
                    name = (remote?.businessName ?: remote?.name)?.trim()?.takeIf { it.isNotEmpty() } ?: current.name,
                    tagline = remote?.tagline?.trim() ?: current.tagline,
                    showTagline = remote?.showTagline ?: current.showTagline,
                    logoUrl = remote?.logoUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: current.logoUrl,
                    customHeaderImage = remote?.customHeaderImage?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
                        ?: current.customHeaderImage,
                    customMenuBackgroundImageUri = remote?.customBackgroundImage?.trim()
                        ?.takeIf { it.startsWith("https://", ignoreCase = true) }
                        ?: current.customMenuBackgroundImageUri
                )
                _settings.value = updated
                preferencesStore?.saveSettings(updated)
                Result.success(updated.themeId)
            } else {
                val msg = when (response.code()) {
                    404 -> "Restaurant '$cleanSlug' was not found on the server."
                    else -> "Could not load theme (HTTP ${response.code()})."
                }
                Result.failure(MenuThemeApiException(response.code(), msg))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(MenuThemeApiException(-1, "Network error while loading current theme.", isOffline = true))
        } catch (_: Exception) {
            Result.failure(MenuThemeApiException(-1, "Unexpected error while loading current theme."))
        }
    }

    suspend fun updateMenuTheme(slug: String, themeId: String): Result<String> {
        val cleanSlug = slug.trim()
        if (cleanSlug.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select a restaurant venue before saving."))
        }
        val cleanThemeId = themeId.trim().lowercase(Locale.US)
        if (!StorefrontThemeCatalog.isAllowedThemeId(cleanThemeId)) {
            return Result.failure(MenuThemeApiException(400, "Invalid theme selection ($themeId)."))
        }
        val baseUrl = _settings.value.serverBaseUrl.trim()
        if (!baseUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(MenuThemeApiException(-2, "Server URL must use HTTPS."))
        }
        val token = _session.value.authToken.trim()
        if (!hasActiveOwnerSession()) {
            return Result.failure(
                MenuThemeApiException(401, "Verified Owner access is missing. Sign in with Google again.")
            )
        }
        val service = getOrCreateApiService()
            ?: return Result.failure(MenuThemeApiException(-1, "API client unavailable. Check server URL."))

        return try {
            val response = service.updateBusinessBranding(
                token = "Bearer $token",
                slug = cleanSlug,
                request = buildBrandingUpdateRequest(_settings.value, cleanThemeId)
            )
            if (response.isSuccessful) {
                val remote = response.body()?.business
                val confirmedTheme = remote?.themeId?.trim()?.lowercase(Locale.US)
                    ?.takeIf { it.isNotEmpty() }
                    ?: response.body()?.themeId?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
                    ?: cleanThemeId
                val updated = _settings.value.copy(
                    businessSlug = cleanSlug,
                    themeId = confirmedTheme,
                    customMenuBackgroundEnabled = confirmedTheme == "custom-background"
                )
                _settings.value = updated
                preferencesStore?.saveSettings(updated)
                Result.success(confirmedTheme)
            } else {
                val message = when (response.code()) {
                    400 -> "Server rejected theme '$cleanThemeId' (HTTP 400). Current theme stayed unchanged."
                    401 -> "Missing or incorrect owner token (HTTP 401). Please re-enter your token."
                    403 -> "Token belongs to another restaurant and cannot change '$cleanSlug' (HTTP 403)."
                    else -> "Server error (HTTP ${response.code()}). Current theme stayed unchanged."
                }
                Result.failure(MenuThemeApiException(response.code(), message))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(
                MenuThemeApiException(
                    -1,
                    "Offline or server unreachable. Current theme stayed unchanged.",
                    isOffline = true
                )
            )
        } catch (_: Exception) {
            Result.failure(
                MenuThemeApiException(-1, "Failed to update menu theme. Current theme stayed unchanged.")
            )
        }
    }

    suspend fun syncBranding(settingsOverride: RestaurantSettings? = null): Result<RestaurantSettings> {
        val target = settingsOverride ?: _settings.value
        val slug = target.businessSlug.trim()
        if (slug.isEmpty()) {
            return Result.success(target)
        }
        if (target.serverBaseUrl != _settings.value.serverBaseUrl || slug != activeBusinessKey()) {
            return Result.failure(IOException("Restaurant changed. Reopen its settings."))
        }
        val service = getOrCreateApiService() ?: return Result.failure(IOException("Check the restaurant server URL."))
        val token = _session.value.authToken.trim()
        if (!hasActiveOwnerSession() || isPreview()) {
            return Result.failure(IOException("Connect owner access to publish branding."))
        }
        return try {
            val response = service.updateBusinessBranding(
                token = "Bearer $token",
                slug = slug,
                request = buildBrandingUpdateRequest(target)
            )
            if (response.isSuccessful) {
                Result.success(_settings.value)
            } else {
                Result.failure(MenuThemeApiException(response.code(), "Could not sync branding (HTTP ${response.code()})."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IOException("Could not reach the menu server."))
        }
    }

    private fun maskSecretIdentifier(raw: String): String {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> ""
            clean.length <= 6 -> "••••${clean.takeLast(2)}"
            else -> "${clean.take(2)}••••${clean.takeLast(4)}"
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun saveCashfreeCredentials(
        environment: String,
        clientId: String,
        clientSecret: String,
        webhookSecret: String = "",
        accountType: String = _settings.value.cashfreeAccountType
    ): Result<CashfreeCredentials> {
        // Gateway credentials are Worker secrets. Accepting them here would expose them in the APK.
        preferencesStore?.loadCashfreeCredentials()
        _cashfreeCredentials.value = CashfreeCredentials()
        updateSettings(_settings.value.copy(
            cashfreeEnvironment = "SANDBOX",
            cashfreeClientIdMasked = "",
            cashfreeCredentialsConfigured = false
        ))
        return Result.failure(IllegalStateException(
            "Cashfree API and webhook secrets are configured on the server only. Do not enter them in the Owner app."
        ))
    }

    suspend fun syncCashfreeKyc(updatedSettings: RestaurantSettings): Result<String> {
        if (updatedSettings.restaurantId != _settings.value.restaurantId ||
            updatedSettings.serverBaseUrl != _settings.value.serverBaseUrl) {
            return Result.failure(IOException("Restaurant changed. Reopen payment settings."))
        }
        if (!hasActiveOwnerSession()) {
            return Result.failure(IOException("Connect owner access before submitting KYC."))
        }
        updateSettings(updatedSettings.copy(cashfreeKycStatus = "PENDING_VERIFICATION", cashfreeKycVerifiedAt = null))
        val current = _settings.value
        val owner = _session.value
        return when (
            val result = paymentGateway.submitKyc(
                bearerToken = "Bearer ${owner.authToken}",
                businessKey = activeBusinessKey(),
                submission = MerchantKycSubmission(
                    accountType = current.cashfreeAccountType,
                    legalName = current.cashfreeLegalName,
                    panNumber = current.cashfreePanNumber,
                    gstin = current.cashfreeGstin,
                    bankAccountNumber = current.cashfreeBankAccountNumber,
                    ifscCode = current.cashfreeIfscCode,
                    upiId = current.cashfreeUpiId
                )
            )
        ) {
            is PaymentResult.Success -> {
                if (current != _settings.value || owner != _session.value) {
                    return Result.failure(IOException("Payment settings changed."))
                }
                // Saving a profile never activates online payments.
                updateSettings(current.copy(cashfreeKycStatus = "SUBMITTED", cashfreeKycMessage = result.value))
                Result.success("SUBMITTED")
            }
            is PaymentResult.Failure -> {
                if (current != _settings.value || owner != _session.value) {
                    return Result.failure(IOException("Payment settings changed."))
                }
                Result.failure(IOException(result.message))
            }
        }
    }

    suspend fun verifyCashfreeStatus(): Result<CashfreeVerifyResponse> {
        val current = _settings.value
        if (!hasActiveOwnerSession()) {
            return Result.failure(MenuThemeApiException(401, "A verified Owner session is required to check payment status."))
        }
        val baseUrl = current.serverBaseUrl.trim()
        if (!baseUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(MenuThemeApiException(-2, "Server URL must use HTTPS."))
        }
        val owner = _session.value
        return when (
            val result = paymentGateway.checkStatus(
                bearerToken = "Bearer ${owner.authToken}",
                businessKey = activeBusinessKey()
            )
        ) {
            is PaymentResult.Success -> {
                if (current != _settings.value || owner != _session.value) {
                    return Result.failure(IOException("Payment settings changed."))
                }
                val status = result.value
                updateSettings(_settings.value.copy(
                    cashfreeEnvironment = "SANDBOX",
                    cashfreeClientIdMasked = "",
                    cashfreeCredentialsConfigured = false,
                    cashfreeKycStatus = status.kycStatus,
                    cashfreeKycVerifiedAt = if (status.isVerified) System.currentTimeMillis() else null,
                    cashfreeKycMessage = status.message
                ))
                Result.success(
                    CashfreeVerifyResponse(
                        kycStatus = status.kycStatus,
                        status = status.kycStatus,
                        verified = status.isVerified,
                        onlineOrdersEnabled = status.onlineOrdersEnabled,
                        message = status.message
                    )
                )
            }
            is PaymentResult.Failure -> {
                if (current != _settings.value || owner != _session.value) {
                    return Result.failure(IOException("Payment settings changed."))
                }
                if (result.requiresReauth) expireOwnerSession()
                updateSettings(_settings.value.copy(
                    cashfreeKycStatus = "PENDING_VERIFICATION",
                    cashfreeKycVerifiedAt = null,
                    cashfreeCredentialsConfigured = false,
                    cashfreeClientIdMasked = "",
                    cashfreeKycMessage = result.message
                ))
                Result.failure(MenuThemeApiException(result.httpCode, result.message, isOffline = result.isOffline))
            }
        }
    }
}
