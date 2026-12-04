package com.msmobile.visitas.util

import android.annotation.SuppressLint
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Looper
import androidx.annotation.RequiresApi
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationListener
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

class AddressProvider(
    private val geocoder: Geocoder,
    private val locationProviderClient: FusedLocationProviderClient,
    private val looper: Looper,
    private val logger: Logger
) {
    suspend fun getAddressListFromCurrentLocation(): List<AddressSpecs> {
        // Get location with retries
        val location = getCurrentLocationWithRetry() ?: return listOf()

        // If we have a location, try to get addresses with retries
        return getAddressesFromLocationWithRetry(location)
    }

    suspend fun getAddressFromLatLong(latitude: Double, longitude: Double): AddressSpecs {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getAddressFromLatLongAsync(latitude, longitude)
        } else {
            getAddressFromLatLongSync(latitude, longitude)
        }
    }

    /** The device's current position, without asking a geocoder for its address. */
    suspend fun getCurrentLatLong(): LatLong? {
        val location = getCurrentLocationWithRetry() ?: return null
        return LatLong(latitude = location.latitude, longitude = location.longitude)
    }

    /** Wraps the static [Geocoder.isPresent] so callers stay mockable. */
    fun isGeocoderAvailable(): Boolean = Geocoder.isPresent()

    /**
     * Looks up only the neighborhood and city of a point. Unlike [getAddressFromLatLong], an answer
     * without a street still counts as [LocalityLookup.Found], and a failure is reported apart from
     * an empty answer so callers can retry it. An empty result list is a failure: the points looked
     * up already carry a street address, so "nothing here" most likely means no connectivity.
     */
    suspend fun lookupLocality(latitude: Double, longitude: Double): LocalityLookup {
        return try {
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getLocalityAddressesAsync(latitude, longitude)
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)
            }
            val address = addresses?.firstOrNull() ?: return LocalityLookup.Failed
            LocalityLookup.Found(neighborhood = address.neighborhood, city = address.city)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.error(TAG, "Failed to look up locality", error)
            LocalityLookup.Failed
        }
    }

    fun calculateDistance(
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double
    ): AddressDistance {
        val results = FloatArray(1)
        Location.distanceBetween(startLatitude, startLongitude, endLatitude, endLongitude, results)
        val distance = results.firstOrNull() ?: return AddressDistance.NoData
        return when {
            distance <= CLOSE_DISTANCE_IN_METERS -> AddressDistance.Nearby(distance)
            distance < MEDIUM_DISTANCE_IN_METERS -> AddressDistance.Medium(distance)
            else -> AddressDistance.FarAway(distance / 1000)
        }
    }

    private suspend fun getCurrentLocationWithRetry(): Location? {
        // Fast path: use last known location if it is recent and accurate enough
        val lastLocation = getLastKnownLocation()
        if (lastLocation != null && isLocationAcceptable(lastLocation, LOCATION_ACCURACY)) {
            return lastLocation
        }

        var attempts = 0
        while (attempts < MAX_RETRY_ATTEMPTS) {
            try {
                val accuracy = LOCATION_ACCURACY + (attempts * LOCATION_ACCURACY_TOLERANCE)
                val location = requestLocation(accuracy)
                if (location != null) {
                    return location
                }
            } catch (error: Exception) {
                if (error is CancellationException) {
                    throw error
                }
                logger.error(TAG, "Failed to get current location", error)
            }

            attempts++
            if (attempts < MAX_RETRY_ATTEMPTS) {
                delay(RETRY_DELAY)
            }
        }
        return null
    }

    private suspend fun getAddressesFromLocationWithRetry(location: Location): List<AddressSpecs> {
        var attempts = 0
        while (attempts < MAX_RETRY_ATTEMPTS) {
            try {
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    getAddressesFromLocationAsync(location)
                } else {
                    getAddressesFromLocation(location)
                }
                if (addresses.isNotEmpty()) {
                    return addresses
                }
            } catch (error: Exception) {
                if (error is CancellationException) {
                    throw error
                }
                logger.error(TAG, "Failed to get addresses from location", error)
            }

            attempts++
            if (attempts < MAX_RETRY_ATTEMPTS) {
                delay(RETRY_DELAY)
            }
        }
        return listOf()
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLastKnownLocation(): Location? {
        return suspendCancellableCoroutine { cont ->
            locationProviderClient.lastLocation
                .addOnSuccessListener { location -> cont.resumeIfActive(location) }
                .addOnFailureListener { cont.resumeIfActive(null) }
                .addOnCanceledListener { cont.resumeIfActive(null) }
        }
    }

    private fun isLocationAcceptable(location: Location, accuracy: Int): Boolean {
        val ageMs = System.currentTimeMillis() - location.time
        return location.hasAccuracy() && location.accuracy < accuracy && ageMs < LAST_LOCATION_MAX_AGE_MS
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestLocation(accuracy: Int): Location? {
        return withTimeoutOrNull(LOCATION_REQUEST_INTERVAL) {
            suspendCancellableCoroutine { cont ->
                var locationListener: LocationListener? = null
                locationListener = LocationListener { location ->
                    if (location.hasAccuracy() && location.accuracy < accuracy) {
                        cont.resumeIfActive(location)
                        locationListener?.let { listener ->
                            locationProviderClient.removeLocationUpdates(listener)
                        }
                    }
                }

                val locationRequest = LocationRequest
                    .Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_REQUEST_INTERVAL)
                    .setMinUpdateDistanceMeters(MIN_UPDATE_DISTANCE_IN_METERS)
                    .build()

                locationProviderClient.requestLocationUpdates(
                    locationRequest,
                    locationListener,
                    looper
                ).addOnFailureListener {
                    cont.resumeIfActive(null)
                }

                cont.invokeOnCancellation {
                    locationListener?.let { listener ->
                        locationProviderClient.removeLocationUpdates(listener)
                    }
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun getAddressesFromLocationAsync(location: Location): List<AddressSpecs> {
        return withTimeoutOrNull(LOCATION_REQUEST_INTERVAL) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(
                    location.latitude,
                    location.longitude,
                    MAX_ADDRESS_RESULTS
                ) { addresses ->
                    val addressSpecs = addresses.mapNotNull { address ->
                        if (address.thoroughfare == null) return@mapNotNull AddressSpecs.NoData
                        address.toAddressSpecs()
                    }
                    cont.resumeIfActive(addressSpecs)
                }
            }
        } ?: listOf()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun getAddressFromLatLongAsync(
        latitude: Double,
        longitude: Double
    ): AddressSpecs {
        return withTimeoutOrNull(LOCATION_REQUEST_INTERVAL) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                    val address = addresses.firstOrNull() ?: run {
                        cont.resumeIfActive(AddressSpecs.NoData)
                        return@getFromLocation
                    }
                    if (address.thoroughfare == null) {
                        cont.resumeIfActive(AddressSpecs.NoData)
                    } else {
                        cont.resumeIfActive(address.toAddressSpecs())
                    }
                }
            }
        } ?: AddressSpecs.NoData
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun getLocalityAddressesAsync(
        latitude: Double,
        longitude: Double
    ): List<Address>? {
        return withTimeoutOrNull(LOCALITY_LOOKUP_TIMEOUT) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(
                    latitude,
                    longitude,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            cont.resumeIfActive(addresses)
                        }

                        override fun onError(errorMessage: String?) {
                            logger.error(TAG, "Failed to look up locality: $errorMessage")
                            cont.resumeIfActive(null)
                        }
                    }
                )
            }
        }
    }

    private fun getAddressesFromLocation(location: Location): List<AddressSpecs> {
        return geocoder.getFromLocation(location.latitude, location.longitude, MAX_ADDRESS_RESULTS)
            .orEmpty()
            .mapNotNull { address ->
                if (address.thoroughfare == null) return@mapNotNull AddressSpecs.NoData
                address.toAddressSpecs()
            }
    }

    private fun getAddressFromLatLongSync(latitude: Double, longitude: Double): AddressSpecs {
        return try {
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            val address = addresses?.firstOrNull() ?: return AddressSpecs.NoData
            if (address.thoroughfare == null) {
                AddressSpecs.NoData
            } else {
                address.toAddressSpecs()
            }
        } catch (error: Exception) {
            logger.error(TAG, "Failed to get address from lat/long", error)
            AddressSpecs.NoData
        }
    }

    private fun Address.toStreetAddressString(): String =
        listOfNotNull(thoroughfare, subThoroughfare).joinToString(", ")

    /**
     * The neighborhood (Brazilian "bairro") is the geocoder's sub-locality. Brazilian results
     * often leave [Address.getLocality] empty and carry the city in the sub-admin area instead.
     */
    private val Address.neighborhood: String? get() = subLocality
    private val Address.city: String? get() = locality ?: subAdminArea

    private fun Address.toAddressSpecs(): AddressSpecs.Data =
        AddressSpecs.Data(
            address = toStreetAddressString(),
            latitude = latitude,
            longitude = longitude,
            neighborhood = neighborhood,
            city = city
        )

    sealed class AddressSpecs {
        data object NoData : AddressSpecs()
        data class Data(
            val address: String,
            val latitude: Double,
            val longitude: Double,
            val neighborhood: String? = null,
            val city: String? = null
        ) : AddressSpecs()
    }

    sealed class LocalityLookup {
        data class Found(val neighborhood: String?, val city: String?) : LocalityLookup()
        data object Failed : LocalityLookup()
    }

    sealed class AddressDistance {
        data object NoData : AddressDistance()
        data class Nearby(val distance: Float) : AddressDistance()
        data class Medium(val distance: Float) : AddressDistance()
        data class FarAway(val distance: Float) : AddressDistance()
    }

    private companion object {
        private const val TAG = "AddressProvider"
        private const val LOCATION_REQUEST_INTERVAL = 3_000L
        private const val LOCALITY_LOOKUP_TIMEOUT = 10_000L
        private const val MAX_ADDRESS_RESULTS = 10
        private const val LOCATION_ACCURACY = 20
        private const val LOCATION_ACCURACY_TOLERANCE = 5
        private const val CLOSE_DISTANCE_IN_METERS = 100.0
        private const val MEDIUM_DISTANCE_IN_METERS = 500.0
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val RETRY_DELAY = 500L // 0.5 seconds
        private const val MIN_UPDATE_DISTANCE_IN_METERS = 0f
        private const val LAST_LOCATION_MAX_AGE_MS = 60_000L // 60 seconds
    }
}