package com.juanca.wheremycar.bluetooth

import android.annotation.SuppressLint
import android.app.Service
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.juanca.wheremycar.MainActivity
import com.juanca.wheremycar.ParkingNotifications
import com.juanca.wheremycar.R
import com.juanca.wheremycar.data.AppDatabase
import com.juanca.wheremycar.data.MarkedRadio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Servicio en primer plano que mantiene el proceso de la app vivo para que las
 * desconexiones de las radios marcadas se registren SIEMPRE (tarea 4).
 *
 * Justificación: las capas del fabricante (Blackview) matan los procesos en
 * segundo plano segundos después de cerrar la app, y con ellas se pierden las
 * entregas de broadcast. Un servicio en primer plano con notificación
 * permanente mantiene la app con prioridad de usuario visible: el killer no la
 * toca y el sistema despierta la app aunque el usuario la deslice del historial.
 *
 * El servicio:
 *  - registra DINÁMICAMENTE los broadcasts ACL (el proceso ya está vivo; no
 *    depende de que el sistema reactive a la app);
 *  - muestra en su notificación fija si hay una radio marcada conectada;
 *  - al desconectarse una radio marcada, guarda la ubicación con
 *    [ParkingRecorder] (fix de GPS forzada si hace falta) y lanza el aviso
 *    «toca para ver en el mapa» (tarea 5);
 *  - se auto-detiene si no queda ninguna radio marcada.
 *
 * [running] permite a [FallbackReceiver] apartarse cuando el servicio ya está
 * escuchando y así no duplicar eventos.
 */
class ParkingWatchService : Service() {

    companion object {
        @Volatile
        var running = false
            private set

        /**
         * Arranca el servicio si no lo está ya (idempotente).
         *
         * v0.4.3: Android 14+ (targetSDK 37) exige tener YA concedido
         * BLUETOOTH_CONNECT para un FGS con tipo CONNECTED_DEVICE; sin él,
         * startForeground revienta con SecurityException y la app se cierra
         * (crash reproducido en Samsung A56 / api35 con instalación nueva).
         * Si falta el permiso NO se lanza el servicio: si se llamara a
         * startForegroundService y luego no hubiera startForeground, Android
         * también cierra la app. Cubre a MainActivity, BootReceiver,
         * FallbackReceiver y la fila «servicio» de Comprobar.
         */
        fun ensureService(context: Context) {
            if (!MainActivity.bluetoothListPermissionGranted(context)) return
            ContextCompat.startForegroundService(
                context,
                Intent(context, ParkingWatchService::class.java),
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val db by lazy { AppDatabase.get(this) }

    /** Radio marcada conectada ahora mismo (para el texto de la notificación). */
    @Volatile
    private var connectedRadio: MarkedRadio? = null

    private val aclReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device =
                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> onConnected(device)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> onDisconnected(device)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // v0.4.3: red de seguridad. Si el servicio se instancia sin el permiso
        // de Bluetooth (p. ej. BootReceiver/FallbackReceiver lanzándolo desde
        // background en Android 14+, donde startForegroundService() puede
        // fallar con ForegroundServiceStartNotAllowedException), no hay nada
        // que vigilar: se para limpiamente en vez de reventar.
        if (!MainActivity.bluetoothListPermissionGranted(this)) {
            stopSelf()
            return
        }
        running = true
        ParkingNotifications.ensureChannels(this)
        ContextCompat.registerReceiver(
            this,
            aclReceiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            },
            // Broadcast protegido enviado por el stack de Bluetooth (otro uid):
            // RECEIVER_EXPORTED es obligatorio o Android 11+ no lo entrega.
            ContextCompat.RECEIVER_EXPORTED,
        )
        checkInitialConnection()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground() SIEMPRE nada más entrar: startForegroundService lo
        // exige en <5 s o el sistema revienta la app (ANR/crash). START_STICKY:
        // si el sistema nos mata por memoria, nos relanza.
        renderNotification()
        try {
            ServiceCompat.startForeground(
                this,
                ParkingNotifications.NOTIF_WATCH,
                ParkingNotifications.watchNotification(this, currentWatchText()),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                else
                    0,
            )
        } catch (e: SecurityException) {
            // v0.4.3: Android 14+ puede relanzarnos (START_STICKY) con el permiso
            // de Bluetooth retirado con el servicio en marcha. Sin el permiso,
            // startForeground revienta; nos auto-detenemos limpiamente en vez de
            // tumbar la app. ensureService() ya no lanza sin permiso, pero el
            // relanzamiento del sistema no pasa por ahí.
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            if (db.markedRadioDao().count() == 0) {
                // Sin radios marcadas no hay nada que vigilar.
                ServiceCompat.stopForeground(this@ParkingWatchService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(aclReceiver) }
        running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onConnected(device: BluetoothDevice) {
        scope.launch {
            val radio = db.markedRadioDao().byAddress(device.address) ?: return@launch
            connectedRadio = radio
            // Marca en prefs: si la app es tumbada a la fuerza estando la radio
            // conectada, nadie registrará la desconexión; al reabrir, la marca
            // huérfana permite recuperarla aproximadamente. Ver ConnectionMarks.
            ConnectionMarks.mark(this@ParkingWatchService, radio.address)
            renderNotification()
        }
    }

    private fun onDisconnected(device: BluetoothDevice) {
        connectedRadio = null
        scope.launch {
            val radio = ParkingRecorder.recordIfMarked(this@ParkingWatchService, device)
            // Solo si se guardó algo (radio marcada): si no, la marca no existe.
            if (radio != null) ConnectionMarks.clear(this@ParkingWatchService, radio.address)
            renderNotification(radio?.let { getString(R.string.watch_text_saved, it.name) })
        }
    }

    private fun currentWatchText(): String =
        connectedRadio?.let { getString(R.string.watch_text_connected, it.name) }
            ?: getString(R.string.watch_text_watching)

    /** Vuelve a pintar la notificación fija del servicio con el estado actual. */
    private fun renderNotification(text: String? = null) {
        ParkingNotifications.notifyWatch(this, text ?: currentWatchText())
    }

    /**
     * Estado de conexión al arrancar (p. ej. tras un relanzamiento START_STICKY
     * dentro del coche, cuando el ACL_CONNECTED ya pasó): pregunta a los perfiles
     * A2DP/HEADSET por sus dispositivos conectados. Si faltan permisos o el
     * perfil no responde, el texto queda en «vigilando» y el próximo ACL lo
     * corrige — el registro en sí no depende de este sondeo.
     */
    @SuppressLint("MissingPermission") // Sin permiso de Bluetooth, getProfileProxy lanza SecurityException y salimos.
    private fun checkInitialConnection() {
        if (!MainActivity.bluetoothListPermissionGranted(this)) return
        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return
        for (profileId in intArrayOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)) {
            try {
                adapter.getProfileProxy(
                    this,
                    object : BluetoothProfile.ServiceListener {
                        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                            val connected = proxy?.connectedDevices.orEmpty().map { it.address }
                            adapter.closeProfileProxy(profile, proxy)
                            if (connected.isEmpty()) return
                            scope.launch { setConnectedFrom(connected) }
                        }

                        override fun onServiceDisconnected(profile: Int) {}
                    },
                    profileId,
                )
            } catch (e: SecurityException) {
                return
            }
        }
    }

    private suspend fun setConnectedFrom(connectedAddresses: List<String>) {
        if (connectedRadio != null) return
        val marked = db.markedRadioDao()
        val radio = connectedAddresses.firstNotNullOfOrNull { marked.byAddress(it) } ?: return
        connectedRadio = radio
        // Misma marca que en el ACL: el sondeo confirma la conexión ahora mismo.
        ConnectionMarks.mark(this, radio.address)
        renderNotification()
    }
}
