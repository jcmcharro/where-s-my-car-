package com.juanca.wheremycar.bluetooth

import android.content.Context
import com.juanca.wheremycar.MainActivity

/**
 * Marcas de «radio conectada» en SharedPreferences: es lo único que sobrevive
 * a un cierre forzoso (el estado en memoria se pierde y alarmas/work se
 * cancelan con la app tumbada).
 *
 * El servicio confirma aquí cada conexión de una radio marcada (ACL o sondeo
 * de perfiles al arrancar). Si la app es tumbada a la fuerza —deslizar en
 * recientes en Blackview y compañía, que además deshabilita [FallbackReceiver]—
 * nadie borra la marca y nadie registra la desconexión. Al reabrir la pantalla,
 * [com.juanca.wheremycar.MainViewModel.recoverLostDisconnections] cruza las
 * marcas con el estado real del Bluetooth y anota la desconexión aproximada
 * que falte.
 */
object ConnectionMarks {

    private const val PREFIX = "watch_connected_"

    private fun prefs(context: Context) =
        context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)

    /** Confirma que la radio [address] está conectada desde ahora. */
    fun mark(context: Context, address: String) {
        prefs(context).edit().putLong(PREFIX + address, System.currentTimeMillis()).apply()
    }

    /** Borra la marca (desconexión registrada o radio eliminada). */
    fun clear(context: Context, address: String) {
        prefs(context).edit().remove(PREFIX + address).apply()
    }

    /** Direcciones con marca de conexión y su última confirmación (epoch ms). */
    fun marks(context: Context): Map<String, Long> =
        prefs(context).all
            .mapNotNull { (key, value) ->
                if (!key.startsWith(PREFIX)) return@mapNotNull null
                val ts = (value as? Number)?.toLong() ?: return@mapNotNull null
                key.removePrefix(PREFIX) to ts
            }
            .toMap()
}
