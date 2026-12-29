package com.juanca.wheremycar.bluetooth

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.location.Location
import com.juanca.wheremycar.ParkingNotifications
import com.juanca.wheremycar.data.AppDatabase
import com.juanca.wheremycar.data.DisconnectionEvent
import com.juanca.wheremycar.data.MarkedRadio
import com.juanca.wheremycar.location.CurrentLocationProvider
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Lógica común de registro de desconexiones, compartida entre
 * [ParkingWatchService] (camino principal) y [FallbackReceiver] (red de
 * seguridad por broadcast de manifest).
 *
 * Diferencia clave con el viejo receiver: si no hay última posición conocida
 * (o está obsoleta — p. ej. el móvil lleva horas en casa y baja del coche a
 * 40 km), se fuerza una fix real con timeout antes de guardar. Así se eliminan
 * los eventos con coordenadas NULL (e inútiles en el mapa). El proceso está
 * vivo (servicio en primer plano) durante los segundos que dura la fix.
 */
object ParkingRecorder {

    /**
     * Registra la desconexión de [device] si su dirección es una radio marcada.
     * Devuelve la radio afectada, o `null` si no estaba marcada (y no se guardó
     * nada).
     */
    suspend fun recordIfMarked(context: Context, device: BluetoothDevice): MarkedRadio? {
        val db = AppDatabase.get(context)
        val radio = db.markedRadioDao().byAddress(device.address) ?: return null

        val location = bestLocation(context)
        val base = DisconnectionEvent(
            radioAddress = radio.address,
            latitude = location?.latitude,
            longitude = location?.longitude,
            timestamp = System.currentTimeMillis(),
        )
        val id = db.disconnectionEventDao().insert(base)
        ParkingNotifications.showSaved(context, base.copy(id = id), radio.name)
        return radio
    }

    /**
     * Recuperación de una desconexión perdida (app tumbada a la fuerza, ver
     * [ConnectionMarks]): no hay radio [BluetoothDevice] (el momento ya pasó) y
     * NO se fuerza un fix de GPS — el teléfono pudo viajar con el coche desde
     * entonces, y una posición sería una mentira. Se anota con la hora
     * aproximada [approxTimestamp] (lo último que se confirmó la conexión) y
     * sin coordenadas; la notificación y la lista lo dicen abiertamente.
     */
    suspend fun recordRecovered(
        context: Context,
        radio: MarkedRadio,
        approxTimestamp: Long,
    ): DisconnectionEvent {
        val db = AppDatabase.get(context)
        val event = DisconnectionEvent(
            radioAddress = radio.address,
            latitude = null,
            longitude = null,
            timestamp = approxTimestamp,
            recovered = true,
        )
        val id = db.disconnectionEventDao().insert(event)
        ParkingNotifications.showSaved(context, event.copy(id = id), radio.name, recovered = true)
        return event.copy(id = id)
    }

    /**
     * Posición del momento de la desconexión vía [CurrentLocationProvider]
     * (GPS + red con CPU despierto y última conocida como red de seguridad).
     */
    private suspend fun bestLocation(context: Context): Location? =
        suspendCancellableCoroutine { cont ->
            CurrentLocationProvider(context).request { location ->
                if (cont.isActive) cont.resume(location)
            }
        }
}
