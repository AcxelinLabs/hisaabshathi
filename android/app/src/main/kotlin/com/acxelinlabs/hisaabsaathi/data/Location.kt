package com.acxelinlabs.hisaabsaathi.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One location fix, only when the worker taps "Use my location": it finds the nearest PIN code
 * on the phone (core/PinDirectory.nearest), which fills in PIN, state and district. The location
 * is not stored, never leaves the phone, and never changes the language.
 *
 * Works with either ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION. Queries every available source
 * in parallel (Fused on Android 12+, Network, GPS) using API 30+ [LocationManager.getCurrentLocation]
 * with a fallback to [LocationManager.requestLocationUpdates] on older Android versions.
 */
object OneLocation {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun get(context: Context, timeoutMs: Long = 20_000): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val locationOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.P || runCatching { lm.isLocationEnabled }.getOrDefault(true)
        val enabled = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val allCandidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            addAll(enabled)
            add(LocationManager.PASSIVE_PROVIDER)
        }.distinct()

        // Prefer the freshest known fix across all providers (including fused/network/passive).
        val known = allCandidates
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        // A fix from the last half hour is accurate enough to identify the PIN/district.
        if (known != null && System.currentTimeMillis() - known.time < 30 * 60 * 1000L) return known
        if (!locationOn) return known

        val live = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { lm.hasProvider(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
            ) add(LocationManager.FUSED_PROVIDER)
            if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            addAll(enabled.filter { it != LocationManager.PASSIVE_PROVIDER })
        }.distinct()

        if (live.isEmpty()) return known

        val fix = CompletableDeferred<Location?>()
        val signals = ArrayList<CancellationSignal>(live.size)
        val listeners = ArrayList<LocationListener>(live.size)
        val pendingCurrent = java.util.concurrent.atomic.AtomicInteger(0)

        // Register callbacks on the main looper so Android's LocationManager delivers reliably.
        // On many OEM ROMs (Vivo/Xiaomi/Samsung), getCurrentLocation() returns null immediately on
        // a cold GPS chip right after permission grant — so we ALSO attach a live FirstFix listener
        // on GPS/Network providers in parallel (cleaned up in finally) so the first attempt succeeds.
        val started = withContext(Dispatchers.Main.immediate) {
            var count = 0
            val executor = ContextCompat.getMainExecutor(context)
            for (provider in live) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    pendingCurrent.incrementAndGet()
                    val ok = runCatching {
                        lm.getCurrentLocation(provider, signal, executor) { loc ->
                            if (loc != null) fix.complete(loc)
                            else if (pendingCurrent.decrementAndGet() == 0 && listeners.isEmpty()) fix.complete(null)
                        }
                    }.isSuccess
                    if (ok) {
                        signals += signal
                        count++
                    } else {
                        pendingCurrent.decrementAndGet()
                    }
                }
                if (provider == LocationManager.GPS_PROVIDER || provider == LocationManager.NETWORK_PROVIDER || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    val listener = FirstFix(fix)
                    val ok = runCatching {
                        lm.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
                    }.isSuccess
                    if (ok) {
                        listeners += listener
                        count++
                    }
                }
            }
            count
        }
        if (started == 0) return known

        return try {
            withTimeoutOrNull(timeoutMs) { fix.await() } ?: known
        } finally {
            signals.forEach { runCatching { it.cancel() } }
            listeners.forEach { l -> runCatching { lm.removeUpdates(l) } }
        }
    }

    /** Worldwide address resolved from coordinates via Android's built-in [Geocoder]. */
    data class WorldAddress(
        val postalCode: String,
        val locality: String,
        val district: String,
        val state: String,
        val country: String,
    )

    /**
     * Resolves any latitude/longitude anywhere in the world into a postal code, city/locality,
     * district/county, state/province, and country using Android's [Geocoder]. Returns null if
     * Geocoder is unavailable or offline.
     */
    suspend fun reverseGeocode(context: Context, lat: Double, lon: Double, timeoutMs: Long = 6_000): WorldAddress? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, java.util.Locale.ENGLISH)
        val addr: Address = withTimeoutOrNull(timeoutMs) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val res = CompletableDeferred<Address?>()
                runCatching {
                    geocoder.getFromLocation(lat, lon, 1) { list -> res.complete(list.firstOrNull()) }
                }.onFailure { res.complete(null) }
                res.await()
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
                }
            }
        } ?: return null

        val country = addr.countryName.orEmpty().trim()
        val admin = addr.adminArea.orEmpty().trim()
        val subAdmin = addr.subAdminArea.orEmpty().trim()
        val locality = addr.locality.orEmpty().trim().ifEmpty { addr.subLocality.orEmpty().trim() }
        val postal = addr.postalCode.orEmpty().trim()
        if (country.isEmpty() && admin.isEmpty() && locality.isEmpty()) return null
        return WorldAddress(
            postalCode = postal,
            locality = locality,
            district = subAdmin.ifEmpty { locality },
            state = admin.ifEmpty { country },
            country = country,
        )
    }

    private class FirstFix(private val target: CompletableDeferred<Location?>) : LocationListener {
        override fun onLocationChanged(location: Location) { target.complete(location) }
        // Android 10 still calls these; they must exist.
        @Deprecated("Deprecated in Android")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }
}
