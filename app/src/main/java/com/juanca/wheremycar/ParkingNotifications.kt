package com.juanca.wheremycar

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.juanca.wheremycar.data.DisconnectionEvent

/**
 * Canales y notificaciones del servicio de aparcamiento:
 *
 *  - Canal [CHANNEL_WATCH] (prioridad BAJA): notificación PERMANENTE del servicio
 *    en primer plano. Es el peaje obligatorio de Android a cambio de que el sistema
 *    no mate el proceso (mantiene fiable el registro de desconexiones).
 *  - Canal [CHANNEL_RESULT] (prioridad NORMAL, con sonido): aviso de «ubicación
 *    guardada» (tarea 5). Al tocarla abre Google Maps con la ubicación marcada si
 *    hay coordenadas; si no las hay, abre la lista de ubicaciones de la radio
 *    (que explica por qué no hay posición).
 */
object ParkingNotifications {

    const val CHANNEL_WATCH = "watch"
    const val CHANNEL_RESULT = "result"

    /** Identificador fijo de la notificación permanente del servicio. */
    const val NOTIF_WATCH = 1
    private const val REQUEST_OPEN_APP = 100

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_WATCH,
                context.getString(R.string.channel_watch_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.channel_watch_desc)
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RESULT,
                context.getString(R.string.channel_result_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.channel_result_desc)
                setSound(Settings.System.DEFAULT_NOTIFICATION_URI, null)
            },
        )
    }

    /** Notificación permanente (obligatoria) del servicio en primer plano. */
    fun watchNotification(context: Context, text: String): android.app.Notification =
        NotificationCompat.Builder(context, CHANNEL_WATCH)
            // Silueta propia generada en art/gen_banners.py (ic_stat_car): coche +
            // bocanube con ? hueco, monocroma plana (el sistema la tiñe del color
            // del status bar; a 24dp nada más que silueta es legible).
            .setSmallIcon(R.drawable.ic_stat_car)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(context))
            .build()

    /** Repinta la notificación fija del servicio sin levantar el primer plano. */
    @SuppressLint("MissingPermission") // POST_NOTIFICATIONS: sin conceder, notify() es un no-op (API 33+); además es la notificación del propio primer plano.
    fun notifyWatch(context: Context, text: String) {
        NotificationManagerCompat.from(context).notify(NOTIF_WATCH, watchNotification(context, text))
    }

    /** Aviso de «nueva ubicación guardada»; el toque abre Maps (o la lista).
     *  [recovered] marca los eventos recuperados a posteriori (app cerrada a la
     *  fuerza): el texto avisa de que la hora es aproximada y sin posición. */
    @SuppressLint("MissingPermission") // Sin POST_NOTIFICATIONS (API 33+) notify() es un no-op silencioso.
    fun showSaved(context: Context, event: DisconnectionEvent, radioName: String, recovered: Boolean = false) {
        val id = event.id.toInt()
        val text = context.getString(
            when {
                recovered -> R.string.saved_text_recovered
                event.latitude != null -> R.string.saved_text
                else -> R.string.saved_text_no_pos
            },
            radioName,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_stat_car)
            .setContentTitle(context.getString(R.string.saved_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(tapIntent(context, event, radioName))
            .build()
        // Sin POST_NOTIFICATIONS concedido (API 33+) notify() es un no-op silencioso.
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /**
     * Toque de la notificación de resultado: con coordenadas abre Google Maps
     * directamente; sin coordenadas abre la lista de ubicaciones de la radio,
     * que ya explica el caso «sin posición».
     */
    private fun tapIntent(
        context: Context,
        event: DisconnectionEvent,
        radioName: String,
    ): PendingIntent {
        val lat = event.latitude
        val lng = event.longitude
        if (lat != null && lng != null) {
            LocationMaps.pendingIntent(context, event.id.toInt(), lat, lng)?.let { return it }
        }
        return PendingIntent.getActivity(
            context,
            event.id.toInt(),
            Intent(context, LocationsActivity::class.java)
                .putExtra(LocationsActivity.EXTRA_ADDRESS, event.radioAddress)
                .putExtra(LocationsActivity.EXTRA_NAME, radioName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_OPEN_APP,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
