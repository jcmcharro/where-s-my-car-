package com.juanca.wheremycar.bluetooth

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Red de seguridad por broadcast de manifest: registra la desconexión cuando el
 * proceso NO está vivo (relanzado por el propio sistema para entregar el
 * broadcast) o cuando el servicio en primer plano no llegó a arrancar.
 *
 * Cuando [ParkingWatchService.running] es `true`, el servicio ya tiene el
 * receptor dinámico escuchando y este receiver se aparta para no duplicar el
 * evento. A cambio intenta reasegurar el servicio ([ensureService]).
 *
 * El guardado usa [goAsync]: sin él, en cuanto onReceive vuelve el sistema
 * congela el proceso y coroutines de dispara-y-olvida se pierden a mitad (era
 * otro agujero del receiver viejo). Con goAsync la coordinación de broadcast
 * sigue viva mientras dura el fix de GPS forzado.
 */
class FallbackReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext

        // Asegurar que el vigilante vuelve a estar vivo (si está en background
        // y sin radios marcadas, el propio servicio se parará solo enseguida).
        // v0.4.3: en Android 14+ el arranque desde background puede ser
        // denegado (ForegroundServiceStartNotAllowedException); no se puede
        // dejar que un receiver reviente la app.
        runCatching { ParkingWatchService.ensureService(app) }

        if (ParkingWatchService.running) return // el servicio ya lo gestiona

        val device =
            intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return

        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                ParkingRecorder.recordIfMarked(app, device)
            } catch (e: Exception) {
                // El evento se pierde pero el proceso sobrevive para el próximo.
            } finally {
                pending.finish()
            }
        }
    }
}
