package com.acropin.owner.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.StaffMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerPreferencesStoreTest {

    @Test
    fun `settings and session persist across store instances`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val writer = OwnerPreferencesStore(context)

        val updatedSettings = RestaurantSettings(
            name = "Bistro Courtyard",
            businessSlug = "bistro-courtyard",
            currencySymbol = "$",
            taxPercentage = 8.5,
            serviceChargePercentage = 3.0,
            autoAcceptOrders = true,
            allowStaffManualCash = false,
            serverBaseUrl = "https://api.example.com",
            hostedOwnerPortalUrl = "https://owner.example.com",
            themeId = "bakery",
            venueType = "Artisan Bakery",
            layoutMode = "grid",
            brandColorHex = "#D97706",
            logoUrl = "https://cdn.example.com/logo.png",
            customMenuBackgroundEnabled = true,
            customMenuBackgroundImageUri = "content://media/picker/123"
        )
        writer.saveSettings(updatedSettings)

        val updatedSession = OwnerSession(
            ownerEmail = "manager@courtyard.com",
            authToken = "tok_verified_999",
            isLoggedIn = false,
            explicitlySignedOut = true,
            signedInAtMillis = 1_750_000_000_000L,
            tokenExpiresAtMillis = 1_750_003_600_000L
        )
        writer.saveSession(updatedSession)

        val reader = OwnerPreferencesStore(context)
        val restoredSettings = reader.loadSettings(RestaurantSettings())
        assertEquals("Bistro Courtyard", restoredSettings.name)
        assertEquals("bistro-courtyard", restoredSettings.businessSlug)
        assertEquals("$", restoredSettings.currencySymbol)
        assertEquals(8.5, restoredSettings.taxPercentage, 0.01)
        assertEquals(3.0, restoredSettings.serviceChargePercentage, 0.01)
        assertTrue(restoredSettings.autoAcceptOrders)
        assertFalse(restoredSettings.allowStaffManualCash)
        assertEquals("https://api.example.com", restoredSettings.serverBaseUrl)
        assertEquals("https://owner.example.com", restoredSettings.hostedOwnerPortalUrl)
        assertEquals("bakery", restoredSettings.themeId)
        assertEquals("Artisan Bakery", restoredSettings.venueType)
        assertEquals("grid", restoredSettings.layoutMode)
        assertEquals("#D97706", restoredSettings.brandColorHex)
        assertEquals("https://cdn.example.com/logo.png", restoredSettings.logoUrl)
        assertTrue(restoredSettings.customMenuBackgroundEnabled)
        assertEquals("content://media/picker/123", restoredSettings.customMenuBackgroundImageUri)

        val restoredSession = reader.loadSession(OwnerSession())
        assertEquals("manager@courtyard.com", restoredSession.ownerEmail)
        assertEquals("tok_verified_999", restoredSession.authToken)
        assertFalse(restoredSession.isLoggedIn)
        assertTrue(restoredSession.explicitlySignedOut)
        assertEquals(1_750_000_000_000L, restoredSession.signedInAtMillis)
        assertEquals(1_750_003_600_000L, restoredSession.tokenExpiresAtMillis)

        val staffList = listOf(
            StaffMember("s1", "Aarav", "Manager", "1122", isActive = true),
            StaffMember("s2", "Meera", "Cashier", "3344", isActive = false)
        )
        writer.saveStaffMembers(staffList)
        val restoredStaff = reader.loadStaffMembers(emptyList())
        assertEquals(staffList, restoredStaff)
    }
}
