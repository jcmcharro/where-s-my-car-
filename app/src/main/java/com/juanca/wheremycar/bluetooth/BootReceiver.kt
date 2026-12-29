package com.juanca.wheremycar.bluetooth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Relanza el servicio vigilante cuando el sistema da permiso para hacerlo:
 * al terminar de arrancar el teléfono y tras actualizar la app. Ambos casos
 * son exenciones conocidas para arrancar un servicio en primer plano desde
 * background.
 *
 * El arranque tras un broadcast ACL (la app fue tumbada y el sistema la despierta
 * para entregar la desconexión) lo hace [FallbackReceiver], que además registra
 * la desconexión él mismo si el servicio no llegara a tiempo.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> ParkingWatchService.ensureService(context.applicationContext)
        }
    }
}
