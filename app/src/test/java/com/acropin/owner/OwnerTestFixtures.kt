package com.acropin.owner

import android.content.Context
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.OwnerRestaurantSession
import com.acropin.owner.data.model.RestaurantSettings
import androidx.test.core.app.ApplicationProvider

private const val OWNER_TEST_PREFS = "acropin_owner_prefs"

internal fun clearOwnerTestPreferences(context: Context = ApplicationProvider.getApplicationContext()) {
    context.getSharedPreferences(OWNER_TEST_PREFS, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
}

internal fun seedOwnerTestSession(
    restaurantId: String = "spice-courtyard",
    businessSlug: String = restaurantId,
    ownerName: String = "Test Owner",
    serverBaseUrl: String = com.acropin.owner.BuildConfig.ACROPIN_BASE_URL,
    easySetupCompleted: Boolean = false,
    context: Context = ApplicationProvider.getApplicationContext()
): OwnerPreferencesStore {
    clearOwnerTestPreferences(context)
    val now = System.currentTimeMillis()
    val store = OwnerPreferencesStore(context.applicationContext)
    store.saveSettings(
        RestaurantSettings(
            restaurantId = restaurantId,
            businessSlug = businessSlug,
            ownerName = ownerName,
            serverBaseUrl = serverBaseUrl,
            easySetupCompleted = easySetupCompleted
        )
    )
    store.saveSession(
        OwnerSession(
            ownerEmail = "owner@example.test",
            restaurantId = restaurantId,
            role = "OWNER",
            authToken = "a".repeat(64),
            isLoggedIn = true,
            displayName = ownerName,
            authProvider = "GOOGLE",
            signedInAtMillis = now,
            tokenExpiresAtMillis = now + 60 * 60 * 1000L,
            explicitlySignedOut = false,
            availableRestaurants = listOf(
                OwnerRestaurantSession(
                    slug = restaurantId,
                    name = "Test Restaurant",
                    sessionToken = "a".repeat(64),
                    expiresAtMillis = now + 60 * 60 * 1000L
                )
            )
        )
    )
    return store
}

internal fun authenticateRepositoryForTest(
    repository: com.acropin.owner.data.repository.AcropinRepository,
    restaurantId: String = "spice-courtyard",
    businessSlug: String = restaurantId,
    ownerName: String = "Test Owner",
    serverBaseUrl: String = com.acropin.owner.BuildConfig.ACROPIN_BASE_URL
) {
    repository.attachPersistence(
        seedOwnerTestSession(
            restaurantId = restaurantId,
            businessSlug = businessSlug,
            ownerName = ownerName,
            serverBaseUrl = serverBaseUrl
        )
    )
}
