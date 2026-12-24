package com.acropin.owner.data.local

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.acropin.owner.BuildConfig
import com.acropin.owner.data.model.OwnerSession
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

sealed interface GoogleSignInOutcome {
    data class Success(
        val email: String,
        val displayName: String,
        val photoUrl: String,
        val idToken: String,
        val expiresAtMillis: Long = 0L
    ) : GoogleSignInOutcome

    data object MissingClientId : GoogleSignInOutcome
    data class NoCredentials(val message: String = "No Google account found on this device") : GoogleSignInOutcome
    data class Unavailable(val message: String = "Google Credential Manager is unavailable on this device") : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

data class GoogleIdTokenClaims(
    val subject: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val expiresAtMillis: Long = 0L,
    val issuedAtMillis: Long = 0L
)

interface CredentialManagerClient {
    suspend fun getCredential(context: Context, request: GetCredentialRequest): GetCredentialResponse
    suspend fun clearCredentialState(context: Context, request: ClearCredentialStateRequest)
}

object AndroidCredentialManagerClient : CredentialManagerClient {
    override suspend fun getCredential(
        context: Context,
        request: GetCredentialRequest
    ): GetCredentialResponse {
        val manager = CredentialManager.create(context)
        return manager.getCredential(request = request, context = context)
    }

    override suspend fun clearCredentialState(
        context: Context,
        request: ClearCredentialStateRequest
    ) {
        CredentialManager.create(context).clearCredentialState(request)
    }
}

object GoogleSignInHelper {

    private val secureRandom = SecureRandom()

    private tailrec fun Context.findHostActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findHostActivity()
        else -> null
    }

    internal fun wrapActivityContext(context: Context): Context {
        val activityContext = context.findHostActivity() ?: context
        return MutableContextWrapper(activityContext)
    }

    fun generateSecureRandomNonce(byteLength: Int = 32): String {
        val randomBytes = ByteArray(byteLength.coerceAtLeast(16))
        secureRandom.nextBytes(randomBytes)
        return Base64.encodeToString(
            randomBytes,
            Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING
        )
    }

    fun formatDisplayNameFromEmail(email: String): String {
        val local = email.trim().substringBefore("@")
        if (local.isBlank()) return "Owner"
        return local.split(Regex("[._-]+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.lowercase(Locale.US).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
            .ifBlank { local }
    }

    fun parseIdTokenClaims(idToken: String): GoogleIdTokenClaims? {
        val parts = idToken.trim().split('.')
        if (parts.size < 2) return null
        return runCatching {
            val payloadBytes = Base64.decode(
                parts[1],
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val json = JSONObject(String(payloadBytes, StandardCharsets.UTF_8))
            val expSeconds = json.optLong("exp", 0L)
            val iatSeconds = json.optLong("iat", 0L)
            GoogleIdTokenClaims(
                subject = json.optString("sub", ""),
                email = json.optString("email", ""),
                displayName = json.optString("name", ""),
                photoUrl = json.optString("picture", ""),
                expiresAtMillis = if (expSeconds > 0L) expSeconds * 1000L else 0L,
                issuedAtMillis = if (iatSeconds > 0L) iatSeconds * 1000L else 0L
            )
        }.getOrNull()
    }

    suspend fun signInWithCredentialManagerIfConfigured(
        context: Context,
        webClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        credentialClient: CredentialManagerClient = AndroidCredentialManagerClient
    ): GoogleSignInOutcome = signInWithCredentialManagerButton(
        context = context,
        webClientId = webClientId,
        credentialClient = credentialClient
    )

    /**
     * Explicit Sign in with Google button flow via Jetpack Credential Manager.
     * Uses GetSignInWithGoogleOption first (recommended when initiated from a button),
     * retries once on GetCredentialInterruptedException, and falls back to GetGoogleIdOption
     * (all device accounts) if NoCredentialException is surfaced before reporting NoCredentials.
     */
    suspend fun signInWithCredentialManagerButton(
        context: Context,
        webClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        credentialClient: CredentialManagerClient = AndroidCredentialManagerClient
    ): GoogleSignInOutcome {
        val cleanClientId = webClientId.trim()
        if (cleanClientId.isEmpty()) {
            return GoogleSignInOutcome.MissingClientId
        }
        val wrappedContext = wrapActivityContext(context)
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(cleanClientId)
            .setNonce(generateSecureRandomNonce())
            .build()
        val buttonRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        val primaryResult = executeCredentialRequest(
            wrappedContext = wrappedContext,
            request = buttonRequest,
            credentialClient = credentialClient
        )
        if (primaryResult !is GoogleSignInOutcome.NoCredentials) {
            return primaryResult
        }

        // Secondary Credential Manager pass with GetGoogleIdOption (non-filtered)
        val fallbackGoogleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(cleanClientId)
            .setAutoSelectEnabled(false)
            .setNonce(generateSecureRandomNonce())
            .build()
        val fallbackRequest = GetCredentialRequest.Builder()
            .addCredentialOption(fallbackGoogleIdOption)
            .build()
        return executeCredentialRequest(
            wrappedContext = wrappedContext,
            request = fallbackRequest,
            credentialClient = credentialClient
        )
    }

    /**
     * Seamless Google Credential Manager flow using GetGoogleIdOption.
     * Attempts authorized accounts with auto-select enabled first. If none are authorized yet
     * (NoCredentialException) and [allowAccountPromptOnNoAuthorized] is true, prompts all Google
     * accounts on the device. When false, stays silent for zero-friction startup auto-reconnect.
     */
    suspend fun signInWithCredentialManagerSilentOrPrompt(
        context: Context,
        allowAccountPromptOnNoAuthorized: Boolean = false,
        webClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        credentialClient: CredentialManagerClient = AndroidCredentialManagerClient
    ): GoogleSignInOutcome {
        val cleanClientId = webClientId.trim()
        if (cleanClientId.isEmpty()) {
            return GoogleSignInOutcome.MissingClientId
        }
        val wrappedContext = wrapActivityContext(context)
        val authorizedOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(cleanClientId)
            .setAutoSelectEnabled(true)
            .setNonce(generateSecureRandomNonce())
            .build()
        val authorizedRequest = GetCredentialRequest.Builder()
            .addCredentialOption(authorizedOption)
            .build()

        val authorizedOutcome = executeCredentialRequest(
            wrappedContext = wrappedContext,
            request = authorizedRequest,
            credentialClient = credentialClient
        )
        if (authorizedOutcome !is GoogleSignInOutcome.NoCredentials || !allowAccountPromptOnNoAuthorized) {
            return authorizedOutcome
        }

        val allAccountsOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(cleanClientId)
            .setAutoSelectEnabled(false)
            .setNonce(generateSecureRandomNonce())
            .build()
        val allAccountsRequest = GetCredentialRequest.Builder()
            .addCredentialOption(allAccountsOption)
            .build()
        return executeCredentialRequest(
            wrappedContext = wrappedContext,
            request = allAccountsRequest,
            credentialClient = credentialClient
        )
    }

    private suspend fun executeCredentialRequest(
        wrappedContext: Context,
        request: GetCredentialRequest,
        credentialClient: CredentialManagerClient
    ): GoogleSignInOutcome {
        return try {
            val response = try {
                credentialClient.getCredential(wrappedContext, request)
            } catch (_: GetCredentialInterruptedException) {
                credentialClient.getCredential(wrappedContext, request)
            }
            extractGoogleIdOutcome(response)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInOutcome.NoCredentials()
        } catch (_: GetCredentialProviderConfigurationException) {
            GoogleSignInOutcome.Unavailable("Google Credential Manager provider is not configured on this device")
        } catch (_: GetCredentialUnsupportedException) {
            GoogleSignInOutcome.Unavailable("Credential Manager is not supported on this device")
        } catch (_: GetCredentialInterruptedException) {
            GoogleSignInOutcome.Error("Google Sign-In was interrupted. Please try again.")
        } catch (e: GetCredentialException) {
            GoogleSignInOutcome.Error(e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message ?: "Google Sign-In failed")
        }
    }

    internal fun extractGoogleIdOutcome(response: GetCredentialResponse): GoogleSignInOutcome {
        val credential = response.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleSignInOutcome.Error("Unsupported credential type returned")
        }
        return try {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val claims = parseIdTokenClaims(googleCredential.idToken)
            val resolvedEmail = googleCredential.id.trim().ifBlank { claims?.email.orEmpty().trim() }
            val resolvedName = googleCredential.displayName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: claims?.displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?: formatDisplayNameFromEmail(resolvedEmail)
            val resolvedPhoto = googleCredential.profilePictureUri
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: claims?.photoUrl.orEmpty()
            GoogleSignInOutcome.Success(
                email = resolvedEmail,
                displayName = resolvedName,
                photoUrl = resolvedPhoto,
                idToken = googleCredential.idToken,
                expiresAtMillis = claims?.expiresAtMillis ?: 0L
            )
        } catch (_: GoogleIdTokenParsingException) {
            GoogleSignInOutcome.Error("Could not parse Google ID token credential")
        }
    }

    suspend fun clearCredentialState(
        context: Context,
        credentialClient: CredentialManagerClient = AndroidCredentialManagerClient
    ) {
        runCatching {
            credentialClient.clearCredentialState(
                wrapActivityContext(context),
                ClearCredentialStateRequest()
            )
        }
    }
}

@Composable
fun SilentGoogleCredentialSignInEffect(
    session: OwnerSession,
    onSuccess: (GoogleSignInOutcome.Success) -> Unit
) {
    // Owner sessions are long-lived server-issued tenant tokens. Do not
    // prompt Google sign-in as a side effect of opening the onboarding screen.
}

@Composable
fun rememberDeviceGoogleSignInLauncher(
    onSuccess: (GoogleSignInOutcome.Success) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
    onLoadingChange: (Boolean) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context) {
        {
            onLoadingChange(true)
            scope.launch {
                when (val outcome = GoogleSignInHelper.signInWithCredentialManagerButton(context)) {
                    is GoogleSignInOutcome.Success -> {
                        onLoadingChange(false)
                        onSuccess(outcome)
                    }
                    GoogleSignInOutcome.Cancelled -> {
                        onLoadingChange(false)
                        onCancelled()
                    }
                    GoogleSignInOutcome.MissingClientId -> {
                        onLoadingChange(false)
                        onError("Google Sign-In isn't set up yet. Add the Web OAuth client ID to enable Owner login.")
                    }
                    is GoogleSignInOutcome.NoCredentials -> {
                        onLoadingChange(false)
                        onError("No Google credentials are available. Add a Google account and try again.")
                    }
                    is GoogleSignInOutcome.Unavailable -> {
                        onLoadingChange(false)
                        onError("Google Credential Manager is unavailable on this device. Update Google Play services and try again.")
                    }
                    is GoogleSignInOutcome.Error -> {
                        onLoadingChange(false)
                        onError(outcome.message)
                    }
                }
            }
        }
    }
}

