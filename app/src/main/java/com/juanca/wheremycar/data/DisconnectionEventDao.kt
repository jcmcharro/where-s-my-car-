package com.juanca.wheremycar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DisconnectionEventDao {

    @Insert
    suspend fun insert(event: DisconnectionEvent): Long

    /** Ubicaciones de una radio, de la más reciente a la más antigua. */
    @Query(
        "SELECT * FROM disconnection_events WHERE radioAddress = :address " +
            "ORDER BY timestamp DESC",
    )
    fun byRadioDesc(address: String): Flow<List<DisconnectionEvent>>

    @Query("DELETE FROM disconnection_events WHERE radioAddress = :address")
    suspend fun deleteByRadio(address: String)

    /**
     * Número de eventos de la radio posteriores a [since]: la reconciliación
     * ([com.juanca.wheremycar.MainViewModel.recoverLostDisconnections]) lo usa
     * para no duplicar una desconexión que el servicio sí llegó a registrar.
     */
    @Query(
        "SELECT COUNT(*) FROM disconnection_events WHERE radioAddress = :address " +
            "AND timestamp >= :since",
    )
    suspend fun hasEventSince(address: String, since: Long): Int
}
