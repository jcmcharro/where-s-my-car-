package com.juanca.wheremycar

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Abre Google Maps (app nativa si está instalada, web si no) marcando una
 * ubicación, de forma que el usuario decide si arranca la navegación.
 *
 * La app nativa se pide directamente (sin [Intent.createChooser]): Android 11+
 * restringe la visibilidad de paquetes, y [com.google.android.apps.maps]
 * declara una <queries> en el manifiesto, así que el intent resuelve.
 */
object LocationMaps {

    /**
     * Intent que abre la ubicación: Maps nativo si existe, web en caso contrario.
     * `null` si ninguna de las dos opciones resuelve (sin app de mapas).
     */
    private fun targetIntent(context: Context, lat: Double, lng: Double): Intent? {
        val geo = Uri.parse("geo:$lat,$lng?z=16&q=${lat},${lng}(${context.getString(R.string.app_name)})")
        val nav = Intent(Intent.ACTION_VIEW, geo)
            .setPackage("com.google.android.apps.maps")
        val web = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps?q=$lat,$lng&z=16"),
        )
        val target =
            if (context.packageManager.queryIntentActivities(nav, 0).isNotEmpty()) nav else web
        return if (context.packageManager.queryIntentActivities(target, 0).isNotEmpty()) target else null
    }

    fun open(context: Context, lat: Double, lng: Double) {
        val target = targetIntent(context, lat, lng)
        if (target == null) {
            Toast.makeText(context, R.string.no_maps_available, Toast.LENGTH_LONG).show()
            return
        }
        try {
            context.startActivity(target)
        } catch (e: Exception) {
            Toast.makeText(context, R.string.no_maps_available, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * [PendingIntent] para el toque de una notificación: abre la ubicación con la
     * misma lógica que [open]. `null` si no hay ningún modo de ver el mapa (la
     * llamada debe decidir un destino alternativo).
     */
    fun pendingIntent(context: Context, requestCode: Int, lat: Double, lng: Double): PendingIntent? =
        targetIntent(context, lat, lng)?.let {
            PendingIntent.getActivity(
                context,
                requestCode,
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
}
