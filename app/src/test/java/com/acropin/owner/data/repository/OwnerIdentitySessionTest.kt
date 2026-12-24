package com.acropin.owner.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.remote.OwnerIdentityApiService
import com.acropin.owner.data.remote.OwnerIdentityMembership
import com.acropin.owner.data.remote.OwnerIdentityRequest
import com.acropin.owner.data.remote.OwnerIdentityResponse
import com.acropin.owner.data.remote.OwnerIdentityRestaurant
import com.acropin.owner.data.remote.OwnerIdentityStaff
import com.acropin.owner.data.remote.OwnerRegistrationRequest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerIdentitySessionTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("acropin_owner_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun restaurant(slug: String, name: String, token: String, expiry: Long) =
        OwnerIdentityRestaurant(
            id = slug,
            slug = slug,
            name = name,
            sessionToken = token,
            expiresAt = expiry
        )

    private fun payload(
        restaurants: List<OwnerIdentityRestaurant>,
        activeSlug: String? = restaurants.firstOrNull()?.slug
    ): OwnerIdentityResponse {
        val expiry = restaurants.firstOrNull()?.expiresAt
        return OwnerIdentityResponse(
            token = restaurants.firstOrNull()?.sessionToken,
            expiresAt = expiry,
            staff = OwnerIdentityStaff(
                id = "google-subject-verified-by-server",
                email = "owner@restaurant.example",
                name = "Verified Owner"
            ),
            activeRestaurantId = activeSlug,
            restaurants = restaurants,
            memberships = restaurants.map {
                OwnerIdentityMembership(
                    restaurant = it.slug,
                    role = "owner",
                    active = true,
                    name = it.name
                )
            }
        )
    }

    private class FakeOwnerIdentityApi(
        var signInResponse: OwnerIdentityResponse,
        var registrationResponse: OwnerIdentityResponse = signInResponse
    ) : OwnerIdentityApiService {
        var exchangedIdToken: String? = null
        var registrationRequest: OwnerRegistrationRequest? = null
        val revokedTokens = mutableListOf<String>()
        var membershipResponse: OwnerIdentityResponse = signInResponse

        override suspend fun exchangeGoogleIdentity(
            request: OwnerIdentityRequest
        ): Response<OwnerIdentityResponse> {
            exchangedIdToken = request.idToken
            return Response.success(signInResponse)
        }

        override suspend fun registerRestaurant(
            request: OwnerRegistrationRequest
        ): Response<OwnerIdentityResponse> {
            registrationRequest = request
            return Response.success(registrationResponse)
        }

        override suspend fun getMemberships(
            authorization: String
        ): Response<OwnerIdentityResponse> = Response.success(membershipResponse)

        override suspend fun revokeSession(
            authorization: String
        ): Response<Unit> {
            revokedTokens += authorization.removePrefix("Bearer ").trim()
            return Response.success(Unit)
        }
    }

    @Test
    fun `Google sign in stores only server-issued restaurant scoped sessions encrypted at rest`() = runTest {
        val expires = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L
        val ownerToken = "a".repeat(64)
        val googleIdToken = "eyJhbGciOiJSUzI1NiJ9.google-id-token.signature"
        val api = FakeOwnerIdentityApi(
            signInResponse = payload(listOf(restaurant("saffron-house", "Saffron House", ownerToken, expires)))
        )
        val repository = AcropinRepository(overrideOwnerIdentityApiService = api)
        repository.attachPersistence(OwnerPreferencesStore(context))

        val result = repository.authenticateWithGoogle(
            idToken = googleIdToken,
            displayName = "Client Display Name",
            photoUrl = "https://example.com/profile.png"
        )

        assertTrue(result.isSuccess)
        val auth = result.getOrThrow()
        assertTrue(auth is OwnerAuthenticationResult.Authenticated)
        assertEquals("saffron-house", repository.session.value.restaurantId)
        assertEquals("OWNER", repository.session.value.role)
        assertEquals("owner@restaurant.example", repository.session.value.ownerEmail)
        assertEquals("Verified Owner", repository.session.value.displayName)
        assertEquals(ownerToken, repository.session.value.authToken)
        assertNotEquals(googleIdToken, repository.session.value.authToken)
        assertTrue(repository.session.value.isGoogleConnected)
        assertEquals(googleIdToken, api.exchangedIdToken)

        val rawPrefs = context.getSharedPreferences("acropin_owner_prefs", Context.MODE_PRIVATE)
        assertFalse(rawPrefs.contains("session_token"))
        assertTrue(rawPrefs.getString("session_token_enc", "").orEmpty().isNotEmpty())
        assertTrue(rawPrefs.getString("session_tenant_sessions_enc", "").orEmpty().isNotEmpty())
        assertNotEquals(googleIdToken, rawPrefs.getString("session_token_enc", ""))

        val restored = AcropinRepository(overrideOwnerIdentityApiService = api)
        restored.attachPersistence(OwnerPreferencesStore(context))
        assertTrue(restored.session.value.isGoogleConnected)
        assertEquals(ownerToken, restored.session.value.authToken)
        assertEquals("saffron-house", restored.session.value.availableRestaurants.single().slug)

        val tokens = restored.logout()
        assertEquals(listOf(ownerToken), tokens)
        restored.revokeOwnerSessions(tokens)
        assertEquals(listOf(ownerToken), api.revokedTokens)
        assertFalse(restored.hasActiveOwnerSession())
    }

    @Test
    fun `verified Google identity without Owner membership requires server registration`() = runTest {
        val expires = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L
        val token = "b".repeat(64)
        val api = FakeOwnerIdentityApi(
            signInResponse = OwnerIdentityResponse(
                staff = OwnerIdentityStaff("verified-subject", "new@restaurant.example", "New Owner"),
                restaurants = emptyList(),
                memberships = emptyList()
            ),
            registrationResponse = payload(listOf(restaurant("new-cafe", "New Cafe", token, expires)), "new-cafe")
        )
        val repository = AcropinRepository(overrideOwnerIdentityApiService = api)
        repository.attachPersistence(OwnerPreferencesStore(context))

        val signIn = repository.authenticateWithGoogle(
            idToken = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ2ZXJpZmllZCJ9.signature",
            displayName = "New Owner",
            photoUrl = ""
        )
        assertTrue(signIn.isSuccess)
        assertEquals(OwnerAuthenticationResult.RegistrationRequired, signIn.getOrThrow())
        assertFalse(repository.session.value.isLoggedIn)
        assertFalse(repository.hasActiveOwnerSession())

        val registration = repository.registerOwnerRestaurant("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ2ZXJpZmllZCJ9.signature", "New Cafe")
        assertTrue(registration.isSuccess)
        assertTrue(registration.getOrThrow() is OwnerAuthenticationResult.Authenticated)
        assertEquals("New Cafe", api.registrationRequest?.restaurantName)
        assertEquals(null, api.registrationRequest?.slug)
        assertTrue(repository.hasActiveOwnerSession())
        assertEquals(token, repository.session.value.authToken)
    }

    @Test
    fun `restaurant switching only accepts an active server issued membership token`() = runTest {
        val expiry = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L
        val firstToken = "c".repeat(64)
        val secondToken = "d".repeat(64)
        val api = FakeOwnerIdentityApi(
            signInResponse = payload(
                listOf(
                    restaurant("north-cafe", "North Cafe", firstToken, expiry),
                    restaurant("south-cafe", "South Cafe", secondToken, expiry)
                )
            )
        )
        val repository = AcropinRepository(overrideOwnerIdentityApiService = api)
        repository.attachPersistence(OwnerPreferencesStore(context))
        repository.authenticateWithGoogle("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJub3J0aCJ9.signature", "Owner", "").getOrThrow()

        val switched = repository.selectOwnerRestaurant("south-cafe")
        assertTrue(switched.isSuccess)
        assertEquals("south-cafe", repository.session.value.restaurantId)
        assertEquals("south-cafe", repository.settings.value.businessSlug)
        assertEquals(secondToken, repository.session.value.authToken)

        val before = repository.session.value
        val rejected = repository.selectOwnerRestaurant("untrusted-slug")
        assertTrue(rejected.isFailure)
        assertEquals(before, repository.session.value)
    }

    @Test
    fun `expired Owner session returned by server is rejected and is not treated as new registration`() = runTest {
        val expiredToken = "e".repeat(64)
        val api = FakeOwnerIdentityApi(
            signInResponse = payload(
                listOf(restaurant("old-cafe", "Old Cafe", expiredToken, System.currentTimeMillis() - 1000L))
            )
        )
        val repository = AcropinRepository(overrideOwnerIdentityApiService = api)
        repository.attachPersistence(OwnerPreferencesStore(context))
        repository.logout() // Release builds begin unauthenticated; leave the debug-only preview session first.

        val result = repository.authenticateWithGoogle("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJub3J0aCJ9.signature", "Owner", "")
        assertTrue(result.isFailure)
        assertFalse(repository.hasActiveOwnerSession())
        assertTrue(repository.session.value.availableRestaurants.isEmpty())
    }
}
