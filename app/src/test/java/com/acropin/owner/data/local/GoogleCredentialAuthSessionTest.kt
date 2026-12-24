package com.acropin.owner.data.local

import android.content.Context
import android.content.MutableContextWrapper
import android.os.Bundle
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.OwnerRestaurantSession
import com.acropin.owner.data.repository.AcropinRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleCredentialAuthSessionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("acropin_owner_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun buildSampleJwt(
        email: String = "owner@restaurant.com",
        name: String = "Priya Nair",
        picture: String = "https://lh3.googleusercontent.com/a/sample",
        expSeconds: Long = 1_900_000_000L,
        iatSeconds: Long = 1_899_996_400L
    ): String {
        val header = Base64.encodeToString(
            """{"alg":"RS256","typ":"JWT"}""".toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING
        )
        val payloadJson = JSONObject().apply {
            put("sub", "109876543210")
            put("email", email)
            put("email_verified", true)
            put("name", name)
            put("picture", picture)
            put("exp", expSeconds)
            put("iat", iatSeconds)
        }.toString()
        val payload = Base64.encodeToString(
            payloadJson.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING
        )
        return "$header.$payload.sig_placeholder"
    }

    private fun buildGoogleIdBundle(
        email: String,
        idToken: String,
        displayName: String? = null,
        photoUrl: String? = null
    ): Bundle = Bundle().apply {
        putString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID", email)
        putString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN", idToken)
        if (displayName != null) {
            putString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_DISPLAY_NAME", displayName)
        }
        if (photoUrl != null) {
            putString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_PROFILE_PICTURE_URI", photoUrl)
        }
    }

    @Test
    fun `generateSecureRandomNonce produces distinct url-safe nonces`() {
        val first = GoogleSignInHelper.generateSecureRandomNonce()
        val second = GoogleSignInHelper.generateSecureRandomNonce()
        assertTrue(first.length >= 20)
        assertNotEquals(first, second)
        assertFalse(first.contains("="))
        assertFalse(first.contains("+"))
        assertFalse(first.contains("/"))
    }

    @Test
    fun `parseIdTokenClaims decodes valid jwt payload and ignores opaque tokens`() {
        val jwt = buildSampleJwt(
            email = "chef@bistro.in",
            name = "Chef Arjun",
            expSeconds = 1_950_000_000L,
            iatSeconds = 1_949_996_400L
        )
        val claims = GoogleSignInHelper.parseIdTokenClaims(jwt)
        assertNotNull(claims)
        assertEquals("109876543210", claims?.subject)
        assertEquals("chef@bistro.in", claims?.email)
        assertEquals("Chef Arjun", claims?.displayName)
        assertEquals(1_950_000_000_000L, claims?.expiresAtMillis)
        assertEquals(1_949_996_400_000L, claims?.issuedAtMillis)

        assertNull(GoogleSignInHelper.parseIdTokenClaims("device_google_abc123"))
    }

    @Test
    fun `button credential manager sign-in wraps context, uses GetSignInWithGoogleOption, and returns claims`() = runTest {
        val capturedContexts = mutableListOf<Context>()
        val capturedRequests = mutableListOf<GetCredentialRequest>()
        val jwt = buildSampleJwt(
            email = "ananya.k@gmail.com",
            name = "Ananya Kapoor",
            photoUrlOrEmpty = "https://lh3.googleusercontent.com/a/ananya"
        )
        val fakeClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                capturedContexts += context
                capturedRequests += request
                val bundle = buildGoogleIdBundle(
                    email = "ananya.k@gmail.com",
                    idToken = jwt,
                    displayName = "Ananya Kapoor",
                    photoUrl = "https://lh3.googleusercontent.com/a/ananya"
                )
                return GetCredentialResponse(
                    CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, bundle)
                )
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }

        val missing = GoogleSignInHelper.signInWithCredentialManagerButton(
            context = context,
            webClientId = "   ",
            credentialClient = fakeClient
        )
        assertEquals(GoogleSignInOutcome.MissingClientId, missing)

        val outcome = GoogleSignInHelper.signInWithCredentialManagerButton(
            context = context,
            webClientId = "test-web-client.apps.googleusercontent.com",
            credentialClient = fakeClient
        )
        assertTrue(outcome is GoogleSignInOutcome.Success)
        val success = outcome as GoogleSignInOutcome.Success
        assertEquals("ananya.k@gmail.com", success.email)
        assertEquals("Ananya Kapoor", success.displayName)
        assertEquals("https://lh3.googleusercontent.com/a/ananya", success.photoUrl)
        assertEquals(jwt, success.idToken)
        assertEquals(1_900_000_000_000L, success.expiresAtMillis)
        assertTrue(capturedContexts.single() is MutableContextWrapper)
        assertTrue(capturedRequests.single().credentialOptions.single() is GetSignInWithGoogleOption)
    }

    private fun buildSampleJwt(
        email: String,
        name: String,
        photoUrlOrEmpty: String
    ): String = buildSampleJwt(
        email = email,
        name = name,
        picture = photoUrlOrEmpty,
        expSeconds = 1_900_000_000L,
        iatSeconds = 1_899_996_400L
    )

    @Test
    fun `button credential manager retries once on interrupt and falls back to GetGoogleIdOption on NoCredentialException`() = runTest {
        var attempts = 0
        val seenOptions = mutableListOf<Any>()
        val jwt = buildSampleJwt(email = "vikram@gmail.com", name = "Vikram Rao")

        val fakeClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                attempts += 1
                seenOptions += request.credentialOptions.single()
                return when (attempts) {
                    1 -> throw GetCredentialInterruptedException("Temporary interruption")
                    2 -> throw NoCredentialException("Button flow returned no credential")
                    else -> GetCredentialResponse(
                        CustomCredential(
                            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
                            buildGoogleIdBundle(
                                email = "vikram@gmail.com",
                                idToken = jwt,
                                displayName = "Vikram Rao"
                            )
                        )
                    )
                }
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }

        val outcome = GoogleSignInHelper.signInWithCredentialManagerButton(
            context = context,
            webClientId = "test-web-client.apps.googleusercontent.com",
            credentialClient = fakeClient
        )
        assertTrue(outcome is GoogleSignInOutcome.Success)
        assertEquals(3, attempts)
        assertTrue(seenOptions[0] is GetSignInWithGoogleOption)
        assertTrue(seenOptions[1] is GetSignInWithGoogleOption)
        assertTrue(seenOptions[2] is GetGoogleIdOption)
        assertFalse((seenOptions[2] as GetGoogleIdOption).filterByAuthorizedAccounts)
    }

    @Test
    fun `silent credential manager respects authorized filter, cancellation, unavailable, and parsing errors`() = runTest {
        val authorizedOptions = mutableListOf<GetGoogleIdOption>()
        val noCredClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                authorizedOptions += request.credentialOptions.single() as GetGoogleIdOption
                throw NoCredentialException("None authorized")
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }

        val silentResult = GoogleSignInHelper.signInWithCredentialManagerSilentOrPrompt(
            context = context,
            allowAccountPromptOnNoAuthorized = false,
            webClientId = "test-web-client.apps.googleusercontent.com",
            credentialClient = noCredClient
        )
        assertTrue(silentResult is GoogleSignInOutcome.NoCredentials)
        assertEquals(1, authorizedOptions.size)
        assertTrue(authorizedOptions.single().filterByAuthorizedAccounts)
        assertTrue(authorizedOptions.single().autoSelectEnabled)

        authorizedOptions.clear()
        val promptResult = GoogleSignInHelper.signInWithCredentialManagerSilentOrPrompt(
            context = context,
            allowAccountPromptOnNoAuthorized = true,
            webClientId = "test-web-client.apps.googleusercontent.com",
            credentialClient = noCredClient
        )
        assertTrue(promptResult is GoogleSignInOutcome.NoCredentials)
        assertEquals(2, authorizedOptions.size)
        assertTrue(authorizedOptions[0].filterByAuthorizedAccounts)
        assertFalse(authorizedOptions[1].filterByAuthorizedAccounts)

        val cancelledClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                throw GetCredentialCancellationException("User cancelled")
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }
        assertEquals(
            GoogleSignInOutcome.Cancelled,
            GoogleSignInHelper.signInWithCredentialManagerButton(
                context = context,
                webClientId = "test-web-client.apps.googleusercontent.com",
                credentialClient = cancelledClient
            )
        )

        val providerUnavailableClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                throw GetCredentialProviderConfigurationException("Provider missing")
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }
        assertTrue(
            GoogleSignInHelper.signInWithCredentialManagerButton(
                context = context,
                webClientId = "test-web-client.apps.googleusercontent.com",
                credentialClient = providerUnavailableClient
            ) is GoogleSignInOutcome.Unavailable
        )

        val unsupportedClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                throw GetCredentialUnsupportedException("Unsupported")
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }
        assertTrue(
            GoogleSignInHelper.signInWithCredentialManagerButton(
                context = context,
                webClientId = "test-web-client.apps.googleusercontent.com",
                credentialClient = unsupportedClient
            ) is GoogleSignInOutcome.Unavailable
        )

        val malformedTokenClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse {
                return GetCredentialResponse(
                    CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())
                )
            }

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) = Unit
        }
        assertTrue(
            GoogleSignInHelper.signInWithCredentialManagerButton(
                context = context,
                webClientId = "test-web-client.apps.googleusercontent.com",
                credentialClient = malformedTokenClient
            ) is GoogleSignInOutcome.Error
        )
    }

    @Test
    fun `clearCredentialState invokes credential client clear request`() = runTest {
        var cleared = false
        val fakeClient = object : CredentialManagerClient {
            override suspend fun getCredential(
                context: Context,
                request: GetCredentialRequest
            ): GetCredentialResponse = error("unused")

            override suspend fun clearCredentialState(
                context: Context,
                request: ClearCredentialStateRequest
            ) {
                cleared = true
            }
        }
        GoogleSignInHelper.clearCredentialState(context, fakeClient)
        assertTrue(cleared)
    }

    @Test
    fun `empty owner session has no local authentication by default`() {
        val session = OwnerSession()
        assertFalse(session.isLoggedIn)
        assertFalse(session.isGoogleConnected)
        assertEquals("", session.ownerEmail)
        assertEquals("", session.restaurantId)
        assertEquals("", session.role)
        assertEquals("", session.authToken)
    }

    @Test
    fun `backend owner session persists encrypted and survives repository restart`() {
        val sessionToken = "a".repeat(64)
        val repo1 = AcropinRepository()
        repo1.attachPersistence(OwnerPreferencesStore(context))
        val store = OwnerPreferencesStore(context)
        val verifiedSession = OwnerSession(
            ownerEmail = "meera.owner@gmail.com",
            restaurantId = "tenant_verified_01",
            role = "OWNER",
            authToken = sessionToken,
            isLoggedIn = true,
            displayName = "Meera Owner",
            photoUrl = "https://lh3.googleusercontent.com/a/meera",
            authProvider = "GOOGLE",
            signedInAtMillis = System.currentTimeMillis(),
            tokenExpiresAtMillis = System.currentTimeMillis() + 86_400_000L,
            availableRestaurants = listOf(
                OwnerRestaurantSession(
                    slug = "tenant_verified_01",
                    name = "Verified Restaurant",
                    sessionToken = sessionToken,
                    expiresAtMillis = System.currentTimeMillis() + 86_400_000L
                )
            )
        )
        store.saveSession(verifiedSession)

        val rawPrefs = context.getSharedPreferences("acropin_owner_prefs", Context.MODE_PRIVATE)
        assertFalse(rawPrefs.contains("session_token"))
        assertTrue(rawPrefs.getString("session_token_enc", "").orEmpty().isNotEmpty())
        assertFalse(rawPrefs.getString("session_token_enc", "").orEmpty().contains(sessionToken))

        val repo2 = AcropinRepository()
        repo2.attachPersistence(OwnerPreferencesStore(context))
        val restored = repo2.session.value
        assertTrue(restored.isLoggedIn)
        assertTrue(restored.isGoogleConnected)
        assertEquals("GOOGLE", restored.authProvider)
        assertEquals("meera.owner@gmail.com", restored.ownerEmail)
        assertEquals("Meera Owner", restored.displayName)
        assertEquals("https://lh3.googleusercontent.com/a/meera", restored.photoUrl)
        assertEquals(sessionToken, restored.authToken)
        assertEquals("tenant_verified_01", restored.restaurantId)
        assertEquals("OWNER", restored.role)
    }

    @Test
    fun `google id token is not accepted as an owner api session`() {
        val jwt = buildSampleJwt(email = "meera.owner@gmail.com", name = "Meera Owner")
        val store = OwnerPreferencesStore(context)
        store.saveSession(
            OwnerSession(
                ownerEmail = "meera.owner@gmail.com",
                restaurantId = "tenant_verified_01",
                role = "OWNER",
                authToken = jwt,
                isLoggedIn = true,
                authProvider = "GOOGLE",
                tokenExpiresAtMillis = System.currentTimeMillis() + 86_400_000L
            )
        )
        val repo = AcropinRepository()
        repo.attachPersistence(OwnerPreferencesStore(context))
        assertFalse(repo.session.value.isLoggedIn)
        assertEquals("", repo.session.value.authToken)
        assertEquals("", repo.session.value.restaurantId)
    }

    @Test
    fun `locally fabricated token is not restored as owner access`() {
        val store = OwnerPreferencesStore(context)
        store.saveSession(
            OwnerSession(
                ownerEmail = "owner@example.com",
                restaurantId = "tenant_local_01",
                role = "OWNER",
                authToken = "local-token-123456",
                isLoggedIn = true
            )
        )
        val repo = AcropinRepository()
        repo.attachPersistence(OwnerPreferencesStore(context))
        assertFalse(repo.session.value.isLoggedIn)
        assertEquals("", repo.session.value.authToken)
    }

}
