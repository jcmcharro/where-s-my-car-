package com.juanca.wheremycar.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lee la posición del momento de la desconexión (GPS primero, red como respaldo).
 *
 * v0.3.2 — antes era un simple `requestSingleUpdate(GPS_PROVIDER)`: un disparo único
 * que, con la pantalla recién apagada (el móvil acaba de bajar del coche), se quedaba
 * sin CPU (suspensión) y sin satélites a la primera y devolvía null casi siempre.
 * Ahora:
 *
 * 1. registra el listener en TODOS los proveedores encendidos (GPS y red);
 * 2. mantiene el CPU despierto con un `PARTIAL_WAKE_LOCK` acotado ([TIMEOUT_MS] +
 *    margen) mientras espera, y acepta solo lecturas NUEVAS (elapsedRealtime posterior
 *    a la petición: los proveedores suelen entregar primero una cacharreada);
 * 3. termina antes de tiempo si llega una lectura con precisión ≤ 25 m (típico GPS
 *    ya fijado) o, si no, con la mejor que hubiera al vencer [TIMEOUT_MS];
 * 4. si nunca hubo lectura nueva, tira de `getLastKnownLocation()` (< 30 min: la última
 *    navegación del trayecto en coche sigue siendo útil para «dónde aparqué»);
 * 5. y si tampoco hay nada, null — como antes.
 */
class CurrentLocationProvider(private val context: Context) {

    companion object {
        private const val TAG = "LocationProvider"
        private const val TIMEOUT_MS = 20_000L
        private const val GOOD_ACCURACY_M = 25f
        private const val LAST_KNOWN_MAX_AGE_MS = 30 * 60_000L
    }

    /** true si el sistema tiene permiso de ubicación (el callback llega siempre, con o sin posición). */
    @SuppressLint("MissingPermission") // comprobado justo debajo
    fun request(callback: (location: Location?) -> Unit): Boolean {
        if (!hasLocationPermission()) {
            Log.i(TAG, "sin permiso de ubicación; no se guardará posición")
            callback(null)
            return false
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = manager.getProviders(true)
        if (providers.isEmpty()) {
            Log.i(TAG, "proveedores de ubicación apagados; se prueba la última conocida")
            callback(lastKnown(manager))
            return false
        }

        val startedAt = SystemClock.elapsedRealtime()
        val finished = AtomicBoolean(false)
        var best: Location? = null
        val handler = Handler(Looper.getMainLooper())

        // CPU despierto mientras buscamos posición (pantalla apagada tras bajar del coche);
        // el tope evita cualquier fuga si algo no llegara a llamar a finish().
        val wakeLock =
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wheremycar:location")
                .apply { setReferenceCounted(false); acquire(TIMEOUT_MS + 5_000L) }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (finished.get()) return
                // caché inicial del proveedor (elapsedRealtimeNanos está en ns; startedAt en ms)
                if (location.elapsedRealtimeNanos / 1_000_000L < startedAt) return
                synchronized(this) {
                    if (best == null || (best!!.accuracy > location.accuracy)) best = location
                }
                if (location.hasAccuracy() && location.accuracy <= GOOD_ACCURACY_M) {
                    finish(manager, best, callback)
                }
            }

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Necesario hasta API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            fun finish(
                manager: LocationManager,
                best: Location?,
                callback: (Location?) -> Unit
            ) {
                if (!finished.compareAndSet(false, true)) return
                runCatching { manager.removeUpdates(this) }
                handler.removeCallbacksAndMessages(null)
                if (wakeLock.isHeld) wakeLock.release()
                val result = best ?: lastKnown(manager).also {
                    if (it != null) Log.i(TAG, "sin lectura nueva; se usa la última conocida " +
                        "(${(SystemClock.elapsedRealtime() - it.elapsedRealtimeNanos / 1_000_000L) / 1000}s antigua)")
                }
                if (result == null) {
                    Log.i(TAG, "sin posición tras ${TIMEOUT_MS / 1000}s")
                } else {
                    Log.i(
                        TAG,
                        "posición ${result.latitude},${result.longitude} " +
                            "hAcc=${if (result.hasAccuracy()) result.accuracy else -1}m " +
                            "proveedor=${result.provider}"
                    )
                }
                callback(result)
            }
        }

        handler.postDelayed(
            { listener.finish(manager, synchronized(listener) { best }, callback) },
            TIMEOUT_MS
        )
        var any = false
        for (provider in providers) {
            // updatePeriodMillis=0: cualquier cambio vale; el filtro de novedad lo pone elapsedRealtime.
            runCatching { manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper()) }
                .onSuccess { any = true }
        }
        if (!any) {
            listener.finish(manager, null, callback)
        }
        return any
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

    /** true si la ubicación está en modo «siempre permitido» (permiso de segundo plano). */
    fun hasBackgroundPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /** Última posición del sistema, si no caducó ([LAST_KNOWN_MAX_AGE_MS]) — p. ej. la del trayecto. */
    @SuppressLint("MissingPermission") // comprobado por quien llama tras el check
    private fun lastKnown(manager: LocationManager): Location? =
        runCatching {
            // `passive` es la caché de fixes QUE PRODUCEN OTROS (Google Maps, etc.): solo es
            // fiable como «dónde estaba el coche» si el sistema nos deja usarla sin límite de
            // primer plano (permiso «siempre permitido»). Con «solo en uso», un fix passive
            // viejo puede ser de hace horas y quedaría un punto falso en Maps: se descarta.
            val bg = hasBackgroundPermission()
            manager.allProviders
                .filter { bg || it != LocationManager.PASSIVE_PROVIDER }
                .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
                .filter { SystemClock.elapsedRealtime() - it.elapsedRealtimeNanos / 1_000_000L < LAST_KNOWN_MAX_AGE_MS }
                .minByOrNull { it.accuracy }
        }.getOrNull()
}
