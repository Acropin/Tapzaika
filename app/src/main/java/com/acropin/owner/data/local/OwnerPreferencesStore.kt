package com.acropin.owner.data.local

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.acropin.owner.data.model.CashfreeCredentials
import com.acropin.owner.data.model.OfferDiscountType
import com.acropin.owner.data.model.OffersDiscountSettings
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.OwnerRestaurantSession
import com.acropin.owner.data.model.RestaurantOffer
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.StaffMember
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class OwnerPreferencesStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // The old format stored KYC fields directly. Upgrade them on the next settings write.
    private fun readPrivateField(key: String, default: String): String {
        val stored = prefs.getString(key, null) ?: return default
        return if (stored.startsWith("encrypted:")) decryptValue(stored.removePrefix("encrypted:")) else stored
    }

    private fun SharedPreferences.Editor.putPrivateField(key: String, value: String): SharedPreferences.Editor {
        if (value.isEmpty()) return remove(key)
        val encrypted = encryptValue(value)
        return if (encrypted.isEmpty()) this else putString(key, "encrypted:$encrypted")
    }

    fun loadSettings(defaults: RestaurantSettings): RestaurantSettings {
        if (!prefs.contains(KEY_SETTINGS_INITIALIZED)) {
            return defaults
        }
        return defaults.copy(
            restaurantId = prefs.getString(KEY_RESTAURANT_ID, defaults.restaurantId) ?: defaults.restaurantId,
            ownerName = prefs.getString(KEY_OWNER_NAME, defaults.ownerName) ?: defaults.ownerName,
            name = prefs.getString(KEY_NAME, defaults.name) ?: defaults.name,
            restaurantAddress = prefs.getString(KEY_RESTAURANT_ADDRESS, defaults.restaurantAddress) ?: defaults.restaurantAddress,
            tagline = prefs.getString(KEY_TAGLINE, defaults.tagline) ?: defaults.tagline,
            showTagline = prefs.getBoolean(KEY_SHOW_TAGLINE, defaults.showTagline),
            currencySymbol = prefs.getString(KEY_CURRENCY, defaults.currencySymbol) ?: defaults.currencySymbol,
            taxPercentage = prefs.getFloat(KEY_TAX_PCT, defaults.taxPercentage.toFloat()).toDouble(),
            serviceChargePercentage = prefs.getFloat(KEY_SERVICE_PCT, defaults.serviceChargePercentage.toFloat()).toDouble(),
            autoAcceptOrders = prefs.getBoolean(KEY_AUTO_ACCEPT, defaults.autoAcceptOrders),
            allowStaffManualCash = prefs.getBoolean(KEY_ALLOW_CASH, defaults.allowStaffManualCash),
            serverBaseUrl = prefs.getString(KEY_SERVER_URL, defaults.serverBaseUrl) ?: defaults.serverBaseUrl,
            hostedOwnerPortalUrl = prefs.getString(KEY_HOSTED_URL, defaults.hostedOwnerPortalUrl) ?: defaults.hostedOwnerPortalUrl,
            themeId = prefs.getString(KEY_THEME_ID, defaults.themeId) ?: defaults.themeId,
            venueType = prefs.getString(KEY_VENUE_TYPE, defaults.venueType) ?: defaults.venueType,
            layoutMode = prefs.getString(KEY_LAYOUT_MODE, defaults.layoutMode) ?: defaults.layoutMode,
            brandColorHex = prefs.getString(KEY_BRAND_COLOR, defaults.brandColorHex) ?: defaults.brandColorHex,
            logoUrl = prefs.getString(KEY_LOGO_URL, defaults.logoUrl) ?: defaults.logoUrl,
            customHeaderImage = prefs.getString(KEY_CUSTOM_HEADER_IMAGE, defaults.customHeaderImage) ?: defaults.customHeaderImage,
            businessSlug = prefs.getString(KEY_BUSINESS_SLUG, defaults.businessSlug) ?: defaults.businessSlug,
            customMenuBackgroundEnabled = prefs.getBoolean(KEY_CUSTOM_BG_ENABLED, defaults.customMenuBackgroundEnabled),
            customMenuBackgroundImageUri = prefs.getString(KEY_CUSTOM_BG_URI, defaults.customMenuBackgroundImageUri) ?: defaults.customMenuBackgroundImageUri,
            cashfreeLegalName = readPrivateField(KEY_CF_LEGAL_NAME, defaults.cashfreeLegalName),
            cashfreePanNumber = readPrivateField(KEY_CF_PAN, defaults.cashfreePanNumber),
            cashfreeGstin = readPrivateField(KEY_CF_GSTIN, defaults.cashfreeGstin),
            cashfreeBankAccountNumber = readPrivateField(KEY_CF_BANK_ACC, defaults.cashfreeBankAccountNumber),
            cashfreeIfscCode = readPrivateField(KEY_CF_IFSC, defaults.cashfreeIfscCode),
            cashfreeUpiId = readPrivateField(KEY_CF_UPI, defaults.cashfreeUpiId),
            cashfreeKycStatus = prefs.getString(KEY_CF_KYC_STATUS, defaults.cashfreeKycStatus)
                ?.let { if (it == "VERIFIED" || it == "ACTIVE") "PENDING_VERIFICATION" else it }
                ?: defaults.cashfreeKycStatus,
            cashfreeAccountType = prefs.getString(KEY_CF_ACCOUNT_TYPE, defaults.cashfreeAccountType) ?: defaults.cashfreeAccountType,
            cashfreeEnvironment = "SANDBOX",
            cashfreeClientIdMasked = "",
            cashfreeCredentialsConfigured = false,
            cashfreeKycVerifiedAt = null,
            cashfreeKycMessage = prefs.getString(KEY_CF_KYC_MESSAGE, defaults.cashfreeKycMessage)
                ?.takeIf { it.isNotBlank() }
                ?: "Payment capability must be confirmed by the server.",
            easySetupCompleted = prefs.getBoolean(KEY_EASY_SETUP_COMPLETED, defaults.easySetupCompleted),
            appLanguageTag = if (prefs.getString(KEY_APP_LANGUAGE, null).equals("hi", ignoreCase = true)) "hi" else "en"
        )
    }

    fun saveSettings(settings: RestaurantSettings) {
        prefs.edit()
            .putBoolean(KEY_SETTINGS_INITIALIZED, true)
            .putString(KEY_RESTAURANT_ID, settings.restaurantId)
            .putString(KEY_OWNER_NAME, settings.ownerName)
            .putString(KEY_NAME, settings.name)
            .putString(KEY_RESTAURANT_ADDRESS, settings.restaurantAddress)
            .putString(KEY_TAGLINE, settings.tagline)
            .putBoolean(KEY_SHOW_TAGLINE, settings.showTagline)
            .putString(KEY_CURRENCY, settings.currencySymbol)
            .putFloat(KEY_TAX_PCT, settings.taxPercentage.toFloat())
            .putFloat(KEY_SERVICE_PCT, settings.serviceChargePercentage.toFloat())
            .putBoolean(KEY_AUTO_ACCEPT, settings.autoAcceptOrders)
            .putBoolean(KEY_ALLOW_CASH, settings.allowStaffManualCash)
            .putString(KEY_SERVER_URL, settings.serverBaseUrl)
            .putString(KEY_HOSTED_URL, settings.hostedOwnerPortalUrl)
            .putString(KEY_THEME_ID, settings.themeId)
            .putString(KEY_VENUE_TYPE, settings.venueType)
            .putString(KEY_LAYOUT_MODE, settings.layoutMode)
            .putString(KEY_BRAND_COLOR, settings.brandColorHex)
            .putString(KEY_LOGO_URL, settings.logoUrl)
            .putString(KEY_CUSTOM_HEADER_IMAGE, settings.customHeaderImage)
            .putString(KEY_BUSINESS_SLUG, settings.businessSlug)
            .putBoolean(KEY_CUSTOM_BG_ENABLED, settings.customMenuBackgroundEnabled)
            .putString(KEY_CUSTOM_BG_URI, settings.customMenuBackgroundImageUri)
            .putPrivateField(KEY_CF_LEGAL_NAME, settings.cashfreeLegalName)
            .putPrivateField(KEY_CF_PAN, settings.cashfreePanNumber)
            .putPrivateField(KEY_CF_GSTIN, settings.cashfreeGstin)
            .putPrivateField(KEY_CF_BANK_ACC, settings.cashfreeBankAccountNumber)
            .putPrivateField(KEY_CF_IFSC, settings.cashfreeIfscCode)
            .putPrivateField(KEY_CF_UPI, settings.cashfreeUpiId)
            .putString(KEY_CF_KYC_STATUS, settings.cashfreeKycStatus)
            .putString(KEY_CF_ACCOUNT_TYPE, settings.cashfreeAccountType)
            .putString(KEY_CF_ENV, "SANDBOX")
            .putString(KEY_CF_CLIENT_ID_MASKED, "")
            .putBoolean(KEY_CF_CREDS_CONFIGURED, false)
            .putLong(KEY_CF_KYC_VERIFIED_AT, settings.cashfreeKycVerifiedAt ?: -1L)
            .putString(KEY_CF_KYC_MESSAGE, settings.cashfreeKycMessage)
            .putBoolean(KEY_EASY_SETUP_COMPLETED, settings.easySetupCompleted)
            .putString(KEY_APP_LANGUAGE, settings.appLanguageTag)
            .apply()
    }

    fun credentialsScope(settings: RestaurantSettings): String =
        "|" + settings.serverBaseUrl.trimEnd('/') + "|" + settings.businessSlug.ifBlank { settings.restaurantId }

    private fun clearCashfreeCredentials() {
        val editor = prefs.edit()
        prefs.all.keys.filter { key ->
            val normalized = key.lowercase()
            (normalized.startsWith("cf_") || normalized.contains("cashfree")) &&
                (normalized.contains("secret") || normalized.contains("client") || normalized.contains("credential") || normalized.contains("creds"))
        }.forEach { key -> editor.remove(key) }
        editor.remove("cf_original_venue")
            .remove(KEY_CF_CLIENT_ID_MASKED)
            .putBoolean(KEY_CF_CREDS_CONFIGURED, false)
            .putString(KEY_CF_ENV, "SANDBOX")
            .apply()
    }

    @Suppress("UNUSED_PARAMETER")
    fun loadCashfreeCredentials(scope: String = ""): CashfreeCredentials {
        // Remove client-side gateway secrets saved by older app versions. The Worker is the only secret store.
        clearCashfreeCredentials()
        return CashfreeCredentials()
    }

    @Suppress("UNUSED_PARAMETER")
    fun saveCashfreeCredentials(credentials: CashfreeCredentials, scope: String = ""): Boolean {
        clearCashfreeCredentials()
        return false
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return@runCatching existing
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            keyGenerator.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGenerator.generateKey()
        }.getOrNull()
    }

    private fun encryptValue(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val key = getOrCreateKeystoreSecretKey()
        if (key != null) {
            val cipherResult = runCatching {
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
                val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                val ctB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
                "ks:$ivB64:$ctB64"
            }.getOrNull()
            if (cipherResult != null) return cipherResult
        }
        if (!com.acropin.owner.BuildConfig.DEBUG) return ""
        return "raw:${Base64.encodeToString(plainText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)}"
    }

    private fun decryptValue(stored: String): String {
        if (stored.isEmpty()) return ""
        return when {
            stored.startsWith("ks:") -> runCatching {
                val parts = stored.removePrefix("ks:").split(":", limit = 2)
                if (parts.size != 2) return ""
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val ct = Base64.decode(parts[1], Base64.NO_WRAP)
                val key = getOrCreateKeystoreSecretKey() ?: return ""
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(ct), StandardCharsets.UTF_8)
            }.getOrDefault("")
            stored.startsWith("raw:") -> runCatching {
                val encoded = stored.removePrefix("raw:")
                String(Base64.decode(encoded, Base64.NO_WRAP), StandardCharsets.UTF_8)
            }.getOrDefault("")
            else -> ""
        }
    }

    fun loadSession(defaults: OwnerSession): OwnerSession {
        if (!prefs.contains(KEY_SESSION_INITIALIZED)) {
            return defaults
        }
        val encryptedToken = prefs.getString(KEY_SESSION_TOKEN_ENC, null)
        val restoredToken = when {
            encryptedToken != null -> if (encryptedToken.isEmpty()) "" else decryptValue(encryptedToken)
            prefs.contains(KEY_SESSION_TOKEN) -> prefs.getString(KEY_SESSION_TOKEN, defaults.authToken) ?: defaults.authToken
            else -> defaults.authToken
        }
        val tenantSessions = runCatching {
            val encrypted = prefs.getString(KEY_SESSION_TENANT_SESSIONS_ENC, null).orEmpty()
            if (encrypted.isBlank()) emptyList() else {
                val json = decryptValue(encrypted)
                val array = JSONArray(json)
                buildList(array.length()) {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        val session = OwnerRestaurantSession(
                            slug = item.optString("slug"),
                            name = item.optString("name"),
                            sessionToken = item.optString("sessionToken"),
                            expiresAtMillis = item.optLong("expiresAtMillis"),
                            payLaterSecret = item.optString("payLaterSecret")
                        )
                        if (session.isUsable()) add(session)
                    }
                }
            }
        }.getOrDefault(emptyList())
        return defaults.copy(
            availableRestaurants = tenantSessions,
            ownerEmail = prefs.getString(KEY_SESSION_EMAIL, defaults.ownerEmail) ?: defaults.ownerEmail,
            restaurantId = prefs.getString(KEY_SESSION_RESTAURANT_ID, defaults.restaurantId) ?: defaults.restaurantId,
            role = prefs.getString(KEY_SESSION_ROLE, defaults.role) ?: defaults.role,
            authToken = restoredToken,
            isLoggedIn = prefs.getBoolean(KEY_SESSION_LOGGED_IN, defaults.isLoggedIn),
            displayName = prefs.getString(KEY_SESSION_DISPLAY_NAME, defaults.displayName) ?: defaults.displayName,
            photoUrl = prefs.getString(KEY_SESSION_PHOTO_URL, defaults.photoUrl) ?: defaults.photoUrl,
            authProvider = prefs.getString(KEY_SESSION_PROVIDER, defaults.authProvider) ?: defaults.authProvider,
            signedInAtMillis = prefs.getLong(KEY_SESSION_SIGNED_IN_AT, defaults.signedInAtMillis),
            tokenExpiresAtMillis = prefs.getLong(KEY_SESSION_TOKEN_EXPIRES_AT, defaults.tokenExpiresAtMillis),
            explicitlySignedOut = prefs.getBoolean(KEY_SESSION_EXPLICIT_LOGOUT, defaults.explicitlySignedOut)
        )
    }

    fun saveSession(session: OwnerSession): Boolean {
        val restaurantsJson = JSONArray().apply {
            session.availableRestaurants.forEach { restaurant ->
                put(
                    JSONObject()
                        .put("slug", restaurant.slug)
                        .put("name", restaurant.name)
                        .put("sessionToken", restaurant.sessionToken)
                        .put("expiresAtMillis", restaurant.expiresAtMillis)
                )
            }
        }.toString()
        val encryptedRestaurants = encryptValue(restaurantsJson)

        val encryptedToken = encryptValue(session.authToken)
        val tenantJson = JSONArray().apply {
            session.availableRestaurants.filter { it.isUsable() }.forEach { item ->
                put(JSONObject().apply {
                    put("slug", item.slug)
                    put("name", item.name)
                    put("sessionToken", item.sessionToken)
                    put("expiresAtMillis", item.expiresAtMillis)
                    put("payLaterSecret", item.payLaterSecret)
                })
            }
        }.toString()
        val encryptedTenantSessions = encryptValue(tenantJson)
        if (session.authToken.isNotEmpty() && encryptedToken.isEmpty()) return false
        if (session.availableRestaurants.isNotEmpty() && encryptedTenantSessions.isEmpty()) return false
        return prefs.edit()
            .putBoolean(KEY_SESSION_INITIALIZED, true)
            .putString(KEY_SESSION_EMAIL, session.ownerEmail)
            .putString(KEY_SESSION_RESTAURANT_ID, session.restaurantId)
            .putString(KEY_SESSION_ROLE, session.role)
            .putString(KEY_SESSION_TOKEN_ENC, encryptedToken)
            .putString(KEY_SESSION_TENANT_SESSIONS_ENC, encryptedTenantSessions)
            .remove(KEY_SESSION_TOKEN)
            .putBoolean(KEY_SESSION_LOGGED_IN, session.isLoggedIn)
            .putString(KEY_SESSION_DISPLAY_NAME, session.displayName)
            .putString(KEY_SESSION_PHOTO_URL, session.photoUrl)
            .putString(KEY_SESSION_PROVIDER, session.authProvider)
            .putLong(KEY_SESSION_SIGNED_IN_AT, session.signedInAtMillis)
            .putLong(KEY_SESSION_TOKEN_EXPIRES_AT, session.tokenExpiresAtMillis)
            .putBoolean(KEY_SESSION_EXPLICIT_LOGOUT, session.explicitlySignedOut)
            .commit()
    }

    fun loadStaffMembers(defaults: List<StaffMember>): List<StaffMember> {
        if (!prefs.contains(KEY_STAFF_INITIALIZED)) {
            return defaults
        }
        val raw = prefs.getString(KEY_STAFF_LIST, null) ?: return defaults
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        StaffMember(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            role = obj.getString("role"),
                            pin = obj.getString("pin"),
                            isActive = obj.optBoolean("isActive", true)
                        )
                    )
                }
            }
        }.getOrDefault(defaults)
    }

    fun saveStaffMembers(staff: List<StaffMember>) {
        val array = JSONArray()
        staff.forEach { member ->
            array.put(
                JSONObject().apply {
                    put("id", member.id)
                    put("name", member.name)
                    put("role", member.role)
                    put("pin", member.pin)
                    put("isActive", member.isActive)
                }
            )
        }
        prefs.edit()
            .putBoolean(KEY_STAFF_INITIALIZED, true)
            .putString(KEY_STAFF_LIST, array.toString())
            .apply()
    }

    fun loadOffersSettings(defaults: OffersDiscountSettings = OffersDiscountSettings(), scope: String = ""): OffersDiscountSettings {
        if (!prefs.contains(KEY_OFFERS_INITIALIZED + scope)) {
            return defaults
        }
        val raw = prefs.getString(KEY_OFFERS_SETTINGS_JSON + scope, null) ?: return defaults
        return runCatching {
            val obj = JSONObject(raw)
            fun parseOfferArray(arr: JSONArray?): List<RestaurantOffer> = buildList {
                if (arr == null) return@buildList
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val typeName = item.optString("discountType", OfferDiscountType.PERCENTAGE.name)
                    val discountType = runCatching {
                        OfferDiscountType.valueOf(typeName)
                    }.getOrDefault(OfferDiscountType.PERCENTAGE)
                    add(
                        RestaurantOffer(
                            id = item.optString("id"),
                            title = item.optString("title"),
                            promoCode = item.optString("promoCode"),
                            discountType = discountType,
                            discountValue = item.optDouble("discountValue", 10.0),
                            minOrderAmount = item.optDouble("minOrderAmount", 0.0),
                            maxDiscountCap = item.optDouble("maxDiscountCap", 0.0),
                            isActive = item.optBoolean("isActive", true),
                            autoApply = item.optBoolean("autoApply", false),
                            description = item.optString("description", ""),
                            memberOnly = item.optBoolean("memberOnly", false)
                        )
                    )
                }
            }
            fun parseHiddenReviewArray(arr: JSONArray?): List<com.acropin.owner.data.model.HiddenReviewOffer> = buildList {
                if (arr == null) return@buildList
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    add(
                        com.acropin.owner.data.model.HiddenReviewOffer(
                            id = if (item.isNull("id")) null else item.optString("id"),
                            title = if (item.isNull("title")) null else item.optString("title"),
                            code = if (item.isNull("code")) null else item.optString("code"),
                            type = if (item.isNull("type")) null else item.optString("type"),
                            value = if (item.isNull("value")) null else item.optDouble("value"),
                            minSubtotal = if (item.isNull("minSubtotal")) null else item.optDouble("minSubtotal"),
                            memberOnly = if (item.isNull("memberOnly")) null else item.optBoolean("memberOnly"),
                            description = if (item.isNull("description")) null else item.optString("description"),
                            enabled = if (item.isNull("enabled")) null else item.optBoolean("enabled")
                        )
                    )
                }
            }
            OffersDiscountSettings(
                offersEnabled = obj.optBoolean("offersEnabled", defaults.offersEnabled),
                allowPromoCodesOnMenu = obj.optBoolean("allowPromoCodesOnMenu", defaults.allowPromoCodesOnMenu),
                autoApplyBestOffer = obj.optBoolean("autoApplyBestOffer", defaults.autoApplyBestOffer),
                happyHourEnabled = obj.optBoolean("happyHourEnabled", defaults.happyHourEnabled),
                happyHourLabel = obj.optString("happyHourLabel", defaults.happyHourLabel),
                happyHourDiscountPercent = obj.optDouble("happyHourDiscountPercent", defaults.happyHourDiscountPercent),
                welcomeLoyaltyPoints = obj.optInt("welcomeLoyaltyPoints", defaults.welcomeLoyaltyPoints),
                googleReviewUrl = obj.optString("googleReviewUrl", defaults.googleReviewUrl),
                offers = parseOfferArray(obj.optJSONArray("offers")),
                phoneOnlyOffers = parseOfferArray(obj.optJSONArray("phoneOnlyOffers")),
                hiddenReviewOffers = parseHiddenReviewArray(obj.optJSONArray("hiddenReviewOffers")),
                hasServerSynced = obj.optBoolean("hasServerSynced", false)
            )
        }.getOrDefault(defaults)
    }

    fun saveOffersSettings(offersSettings: OffersDiscountSettings, scope: String = "") {
        fun encodeOfferArray(list: List<RestaurantOffer>): JSONArray = JSONArray().apply {
            list.forEach { offer ->
                put(
                    JSONObject().apply {
                        put("id", offer.id)
                        put("title", offer.title)
                        put("promoCode", offer.promoCode)
                        put("discountType", offer.discountType.name)
                        put("discountValue", offer.discountValue)
                        put("minOrderAmount", offer.minOrderAmount)
                        put("maxDiscountCap", offer.maxDiscountCap)
                        put("isActive", offer.isActive)
                        put("autoApply", offer.autoApply)
                        put("description", offer.description)
                        put("memberOnly", offer.memberOnly)
                    }
                )
            }
        }
        fun encodeHiddenReviewArray(list: List<com.acropin.owner.data.model.HiddenReviewOffer>): JSONArray = JSONArray().apply {
            list.forEach { offer ->
                put(
                    JSONObject().apply {
                        put("id", offer.id ?: JSONObject.NULL)
                        put("title", offer.title ?: JSONObject.NULL)
                        put("code", offer.code ?: JSONObject.NULL)
                        put("type", offer.type ?: JSONObject.NULL)
                        put("value", offer.value ?: JSONObject.NULL)
                        put("minSubtotal", offer.minSubtotal ?: JSONObject.NULL)
                        put("memberOnly", offer.memberOnly ?: JSONObject.NULL)
                        put("description", offer.description ?: JSONObject.NULL)
                        put("enabled", offer.enabled ?: JSONObject.NULL)
                    }
                )
            }
        }
        val payload = JSONObject().apply {
            put("offersEnabled", offersSettings.offersEnabled)
            put("allowPromoCodesOnMenu", offersSettings.allowPromoCodesOnMenu)
            put("autoApplyBestOffer", offersSettings.autoApplyBestOffer)
            put("happyHourEnabled", offersSettings.happyHourEnabled)
            put("happyHourLabel", offersSettings.happyHourLabel)
            put("happyHourDiscountPercent", offersSettings.happyHourDiscountPercent)
            put("welcomeLoyaltyPoints", offersSettings.welcomeLoyaltyPoints)
            put("googleReviewUrl", offersSettings.googleReviewUrl)
            put("offers", encodeOfferArray(offersSettings.offers))
            put("phoneOnlyOffers", encodeOfferArray(offersSettings.phoneOnlyOffers))
            put("hiddenReviewOffers", encodeHiddenReviewArray(offersSettings.hiddenReviewOffers))
            put("hasServerSynced", offersSettings.hasServerSynced)
        }
        prefs.edit()
            .putBoolean(KEY_OFFERS_INITIALIZED + scope, true)
            .putString(KEY_OFFERS_SETTINGS_JSON + scope, payload.toString())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "acropin_owner_prefs"
        private const val KEY_SETTINGS_INITIALIZED = "settings_initialized"
        private const val KEY_RESTAURANT_ID = "restaurant_id"
        private const val KEY_OWNER_NAME = "owner_name"
        private const val KEY_NAME = "restaurant_name"
        private const val KEY_RESTAURANT_ADDRESS = "restaurant_address"
        private const val KEY_TAGLINE = "restaurant_tagline"
        private const val KEY_SHOW_TAGLINE = "restaurant_show_tagline"
        private const val KEY_CURRENCY = "currency_symbol"
        private const val KEY_TAX_PCT = "tax_percentage"
        private const val KEY_SERVICE_PCT = "service_charge_percentage"
        private const val KEY_AUTO_ACCEPT = "auto_accept_orders"
        private const val KEY_ALLOW_CASH = "allow_staff_manual_cash"
        private const val KEY_SERVER_URL = "server_base_url"
        private const val KEY_HOSTED_URL = "hosted_owner_portal_url"
        private const val KEY_THEME_ID = "storefront_theme_id"
        private const val KEY_VENUE_TYPE = "storefront_venue_type"
        private const val KEY_LAYOUT_MODE = "storefront_layout_mode"
        private const val KEY_BRAND_COLOR = "storefront_brand_color"
        private const val KEY_LOGO_URL = "storefront_logo_url"
        private const val KEY_CUSTOM_HEADER_IMAGE = "storefront_custom_header_image"
        private const val KEY_BUSINESS_SLUG = "business_slug"
        private const val KEY_CUSTOM_BG_ENABLED = "custom_menu_bg_enabled"
        private const val KEY_CUSTOM_BG_URI = "custom_menu_bg_uri"
        private const val KEY_CF_LEGAL_NAME = "cf_kyc_legal_name"
        private const val KEY_CF_PAN = "cf_kyc_pan"
        private const val KEY_CF_GSTIN = "cf_kyc_gstin"
        private const val KEY_CF_BANK_ACC = "cf_kyc_bank_acc"
        private const val KEY_CF_IFSC = "cf_kyc_ifsc"
        private const val KEY_CF_UPI = "cf_kyc_upi"
        private const val KEY_CF_KYC_STATUS = "cf_kyc_status"
        private const val KEY_CF_ACCOUNT_TYPE = "cf_kyc_account_type"
        private const val KEY_CF_ENV = "cf_environment"
        private const val KEY_CF_CLIENT_ID_MASKED = "cf_client_id_masked"
        private const val KEY_CF_CREDS_CONFIGURED = "cf_creds_configured"
        private const val KEY_CF_KYC_VERIFIED_AT = "cf_kyc_verified_at"
        private const val KEY_CF_KYC_MESSAGE = "cf_kyc_message"
        private const val KEY_EASY_SETUP_COMPLETED = "easy_setup_completed"
        private const val KEY_CF_CREDS_INITIALIZED = "cf_creds_initialized"
        private const val KEY_CF_CRED_ID_ENC = "cf_cred_id_enc"
        private const val KEY_CF_CRED_SECRET_ENC = "cf_cred_secret_enc"
        private const val KEY_CF_CRED_WEBHOOK_ENC = "cf_cred_webhook_enc"
        private const val KEY_APP_LANGUAGE = "app_language_tag"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "acropin_cashfree_creds_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_SESSION_INITIALIZED = "session_initialized"
        private const val KEY_SESSION_EMAIL = "session_email"
        private const val KEY_SESSION_RESTAURANT_ID = "session_restaurant_id"
        private const val KEY_SESSION_ROLE = "session_role"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_SESSION_TOKEN_ENC = "session_token_enc"
        private const val KEY_SESSION_TENANT_SESSIONS_ENC = "session_tenant_sessions_enc"
        private const val KEY_SESSION_LOGGED_IN = "session_logged_in"
        private const val KEY_SESSION_DISPLAY_NAME = "session_display_name"
        private const val KEY_SESSION_PHOTO_URL = "session_photo_url"
        private const val KEY_SESSION_PROVIDER = "session_auth_provider"
        private const val KEY_SESSION_SIGNED_IN_AT = "session_signed_in_at"
        private const val KEY_SESSION_TOKEN_EXPIRES_AT = "session_token_expires_at"
        private const val KEY_SESSION_EXPLICIT_LOGOUT = "session_explicit_logout"

        private const val KEY_STAFF_INITIALIZED = "staff_initialized"
        private const val KEY_STAFF_LIST = "staff_members_json"

        private const val KEY_OFFERS_INITIALIZED = "offers_initialized"
        private const val KEY_OFFERS_SETTINGS_JSON = "offers_discount_settings_json"
    }
}
