package com.juanca.wheremycar.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "disconnection_events",
    indices = [Index("radioAddress"), Index("timestamp")],
)
data class DisconnectionEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val radioAddress: String,
    val latitude: Double?,
    val longitude: Double?,
    val timestamp: Long,
    /**
     * `true` si lo registró la reconciliación al reabrir la app (bug del
     * force-stop): la desconexión ocurrió con la app muerta, así que la hora es
     * aproximada (última conexión confirmada) y NO hay posición. `false` en los
     * eventos normales del servicio/fallback.
     */
    @ColumnInfo(defaultValue = "0") val recovered: Boolean = false,
)
