package com.juanca.wheremycar.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import com.juanca.wheremycar.MainActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foto rápida del estado de conexión del Bluetooth al pintar la pantalla:
 * direcciones de los dispositivos conectados por los perfiles A2DP (música) y
 * HEADSET (manos libres), que son los que usa una radio de coche. Es la misma
 * fuente que [ParkingWatchService.checkInitialConnection]: los eventos ACL ya
 * pasados antes de abrir la app no los vio nadie, y `getConnectionState` por
 * perfil no existe como consulta fiable sin proxy.
 *
 * Devuelve `null` (no lista vacía) cuando la foto NO es fiable: sin permiso de
 * Bluetooth, sin adaptador, Bluetooth apagado o algún perfil sin responder a
 * tiempo (una radio conectada podría esconderse en el perfil mudo). El llamador
 * debe tratarlo como «no sé»: la reconciliación de desconexiones perdidas
 * ([com.juanca.wheremycar.MainViewModel.recoverLostDisconnections]) necesita
 * distinguir «desconectado de verdad» (lista, aunque vacía) de «el sistema no
 * contesta» (null) para no inventarse desconexiones.
 */
object ConnectionStatus {

    /** Perfiles que puede tener conectados la radio del coche. */
    private val RADIO_PROFILES = intArrayOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)

    @SuppressLint("MissingPermission") // El permiso se comprueba antes con bluetoothListPermissionGranted.
    suspend fun connectedAddressesOrNull(context: Context): List<String>? = coroutineScope {
        if (!MainActivity.bluetoothListPermissionGranted(context)) return@coroutineScope null
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return@coroutineScope null
        if (!adapter.isEnabled) return@coroutineScope null

        // getProfileProxy es asíncrono (callback): un Deferred por perfil con
        // timeout por si el servicio Bluetooth no contestase. null = perfil que
        // no responde (petición rechazada o timeout); lista = foto válida.
        val perProfile = RADIO_PROFILES.map { profileId ->
            val result = CompletableDeferred<List<String>>()
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                    val connected = proxy?.connectedDevices.orEmpty().map { it.address }
                    adapter.closeProfileProxy(profile, proxy)
                    result.complete(connected)
                }

                override fun onServiceDisconnected(profile: Int) {
                    result.complete(emptyList())
                }
            }
            val requested = runCatching { adapter.getProfileProxy(context, listener, profileId) }
                .getOrDefault(false)
            if (!requested) null else withTimeoutOrNull(2_000) { result.await() }
        }
        if (perProfile.any { it == null }) return@coroutineScope null
        perProfile.filterNotNull().flatten().distinct()
    }
}
