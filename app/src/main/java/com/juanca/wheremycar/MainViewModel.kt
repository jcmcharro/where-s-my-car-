package com.juanca.wheremycar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.juanca.wheremycar.bluetooth.ConnectionMarks
import com.juanca.wheremycar.bluetooth.ParkingRecorder
import com.juanca.wheremycar.data.AppDatabase
import com.juanca.wheremycar.data.DisconnectionEvent
import com.juanca.wheremycar.data.MarkedRadio
import com.juanca.wheremycar.data.RadioWithLast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)

    val radios: StateFlow<List<RadioWithLast>> =
        db.markedRadioDao().observeAllWithLast()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Direcciones MAC de las radios conectadas ahora mismo (ACL vivo). */
    private val _connected = MutableStateFlow<Set<String>>(emptySet())
    val connected: StateFlow<Set<String>> = _connected.asStateFlow()

    /** ACL subiendo: la bola verde se enciende (tarea 1). */
    fun onAclConnected(address: String) {
        _connected.update { it + address }
    }

    /** ACL cayendo: la bola verde se apaga. */
    fun onAclDisconnected(address: String) {
        _connected.update { it - address }
    }

    /**
     * Snapshot de estado de conexión al pintar la pantalla (los eventos ACL ya
     * pasados antes de abrir la app no los vio nadie). SOLO SUMA: un perfil
     * (A2DP/HEADSET) desconectado no implica ACL caído; apagar es cosa de
     * [onAclDisconnected].
     */
    fun onConnectedSnapshot(addresses: List<String>) {
        if (addresses.isNotEmpty()) _connected.update { it + addresses }
    }

    /**
     * Reconciliación (bug del force-stop): si el launcher tumba la app a la
     * fuerza —deslizar en recientes en Blackview y compañía— el proceso muere,
     * el sistema deshabilita [com.juanca.wheremycar.bluetooth.FallbackReceiver]
     * y la desconexión que ocurra con la app ya muerta se pierde. Las marcas de
     * conexión en SharedPreferences ([ConnectionMarks]) sobreviven: aquí se
     * cruzan con la foto real del Bluetooth. Marca huérfana (la radio ya no
     * está conectada) y sin evento desde la marca → el servicio nunca llegó a
     * registrarla: se anota una desconexión APROXIMADA (hora de la última
     * conexión confirmada, sin posición — no se miente con un GPS tardío) y se
     * avisa con la notificación de siempre.
     *
     * [connected] = foto de perfiles de [ConnectionStatus] (misma llamada que
     * alimenta [onConnectedSnapshot]); `null` = no fiable: no se inventa nada.
     * Idempotente: la marca se consume al recuperar. Debe correr en dispatcher
     * de fondo (toca prefs y BD).
     */
    suspend fun recoverLostDisconnections(connected: List<String>?) {
        if (connected == null) return
        val app = getApplication<Application>()
        val marks = ConnectionMarks.marks(app)
        if (marks.isEmpty()) return
        val radios = AppDatabase.get(app).markedRadioDao()
        val events = AppDatabase.get(app).disconnectionEventDao()
        for ((address, markedSince) in marks) {
            if (address in connected) continue // sigue en el coche: nada que recuperar
            val radio = radios.byAddress(address)
            if (radio == null || events.hasEventSince(address, markedSince) == 0) {
                // Radio marcada con desconexión sin registrar (o radio ya
                // eliminada, donde basta consumir la marca huérfana).
                if (radio != null) {
                    ParkingRecorder.recordRecovered(app, radio, approxTimestamp = markedSince)
                }
            }
            ConnectionMarks.clear(app, address)
        }
    }

    fun addRadio(name: String, address: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.markedRadioDao().upsert(MarkedRadio(address = address, name = name))
        }
    }

    fun renameRadio(radio: MarkedRadio, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.markedRadioDao().rename(radio.id, name)
        }
    }

    fun removeRadio(radio: MarkedRadio) {
        viewModelScope.launch(Dispatchers.IO) {
            db.markedRadioDao().deleteById(radio.id)
            db.disconnectionEventDao().deleteByRadio(radio.address)
            ConnectionMarks.clear(getApplication(), radio.address)
            ParkingPhotos.delete(getApplication(), radio.id)
        }
    }

    /** Ubicaciones guardadas de una radio, de la más reciente a la más antigua. */
    fun eventsFor(address: String): Flow<List<DisconnectionEvent>> =
        db.disconnectionEventDao().byRadioDesc(address)
}
