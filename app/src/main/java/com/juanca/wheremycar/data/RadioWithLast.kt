package com.juanca.wheremycar.data

import androidx.room.Embedded

/**
 * Proyección de un [MarkedRadio] con el momento de su última desconexión
 * (si la hay). [lastDisconnection] es null si el radio nunca ha desconectado.
 */
data class RadioWithLast(
    @Embedded val radio: MarkedRadio,
    val lastDisconnection: Long?,
)
