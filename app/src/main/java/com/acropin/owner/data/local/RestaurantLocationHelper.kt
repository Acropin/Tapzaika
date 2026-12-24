package com.acropin.owner.data.local

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedRestaurantLocation(
    val formattedAddress: String,
    val countryCode: String? = null
)

class LocationServicesDisabledException(
    message: String = "Location services (GPS) are turned off. Enable Location or enter your address manually."
) : IllegalStateException(message)

object RestaurantLocationHelper {

    private const val FRESH_LOCATION_MAX_AGE_MS = 2 * 60 * 1000L

    fun hasPreciseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(context: Context): Boolean {
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarseGranted || hasPreciseLocationPermission(context)
    }

    fun isLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { locationManager.isLocationEnabled }.getOrDefault(false)
        } else {
            runCatching {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentAddress(context: Context): Result<ResolvedRestaurantLocation> {
        if (!hasLocationPermission(context)) {
            return Result.failure(SecurityException("Location permission is required."))
        }

        val locationEnabled = isLocationEnabled(context)

        // Fast path: check cached location first if GPS is off, or use fresh location if available
        val location = if (!locationEnabled) {
            resolveBestLastKnownLocation(context)
                ?: return Result.failure(LocationServicesDisabledException())
        } else {
            val freshCached = resolveBestLastKnownLocation(context)?.takeIf { cached ->
                val ageMs = System.currentTimeMillis() - cached.time
                cached.time > 0L && ageMs in 0L..FRESH_LOCATION_MAX_AGE_MS
            }
            freshCached
                ?: resolveViaFusedClient(context)
                ?: resolveViaLocationManager(context)
                ?: resolveBestLastKnownLocation(context)
                ?: return Result.failure(
                    IllegalStateException("Could not detect current location. Move outdoors or enter your address manually.")
                )
        }

        val geocoded = reverseGeocode(context, location.latitude, location.longitude)
        if (geocoded != null && geocoded.formattedAddress.isNotBlank()) {
            return Result.success(geocoded)
        }

        val fallbackCoords = String.format(
            Locale.US,
            "%.4f, %.4f",
            location.latitude,
            location.longitude
        )
        return Result.success(
            ResolvedRestaurantLocation(
                formattedAddress = fallbackCoords,
                countryCode = Locale.getDefault().country
            )
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveBestLastKnownLocation(context: Context): Location? {
        val fusedLast = runCatching {
            val client = LocationServices.getFusedLocationProviderClient(context)
            withTimeoutOrNull(1_500L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    try {
                        client.lastLocation
                            .addOnSuccessListener { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                            .addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                            .addOnCanceledListener {
                                if (cont.isActive) cont.resume(null)
                            }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }.getOrNull()

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val lmCandidates = buildList {
            if (fusedLast != null) add(fusedLast)
            if (locationManager != null) {
                listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                ).forEach { provider ->
                    runCatching { locationManager.getLastKnownLocation(provider) }
                        .getOrNull()
                        ?.let(::add)
                }
            }
        }
        return lmCandidates.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveViaFusedClient(context: Context): Location? {
        val client = runCatching {
            LocationServices.getFusedLocationProviderClient(context)
        }.getOrNull() ?: return null

        val primaryPriority = if (hasPreciseLocationPermission(context)) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val current = requestFusedCurrent(client, primaryPriority, timeoutMs = 4_000L)
        if (current != null) return current

        // Secondary balanced-power fallback for indoors / emulators where GPS fix times out
        if (primaryPriority == Priority.PRIORITY_HIGH_ACCURACY) {
            val balanced = requestFusedCurrent(client, Priority.PRIORITY_BALANCED_POWER_ACCURACY, timeoutMs = 3_000L)
            if (balanced != null) return balanced
        }

        return withTimeoutOrNull(1_500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                try {
                    client.lastLocation
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                        .addOnCanceledListener {
                            if (cont.isActive) cont.resume(null)
                        }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedCurrent(
        client: com.google.android.gms.location.FusedLocationProviderClient,
        priority: Int,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            val tokenSource = CancellationTokenSource()
            cont.invokeOnCancellation { tokenSource.cancel() }
            try {
                client.getCurrentLocation(priority, tokenSource.token)
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
                    .addOnCanceledListener {
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveViaLocationManager(context: Context): Location? {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val enabledProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
            if (runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (provider in enabledProviders) {
                val fresh = withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        try {
                            locationManager.getCurrentLocation(
                                provider,
                                signal,
                                context.mainExecutor
                            ) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }

        return null
    }

    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): ResolvedRestaurantLocation? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3_500L) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        )
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }.getOrNull()
            }
        }
        return address?.let {
            val formatted = formatAddress(it)
            ResolvedRestaurantLocation(
                formattedAddress = formatted,
                countryCode = it.countryCode
            )
        }
    }

    internal fun formatAddress(address: Address): String {
        val street = listOfNotNull(
            address.subThoroughfare?.trim()?.takeIf { it.isNotEmpty() },
            address.thoroughfare?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" ").ifBlank { null }

        val parts = listOfNotNull(
            street ?: address.featureName?.trim()?.takeIf {
                it.isNotEmpty() && !it.all { ch -> ch.isDigit() }
            },
            address.subLocality?.trim()?.takeIf { it.isNotEmpty() },
            address.locality?.trim()?.takeIf { it.isNotEmpty() },
            address.adminArea?.trim()?.takeIf { it.isNotEmpty() },
            address.postalCode?.trim()?.takeIf { it.isNotEmpty() }
        ).distinct()

        if (parts.isNotEmpty()) {
            return parts.joinToString(", ")
        }
        return runCatching { address.getAddressLine(0) }.getOrNull()?.trim().orEmpty()
    }
}
