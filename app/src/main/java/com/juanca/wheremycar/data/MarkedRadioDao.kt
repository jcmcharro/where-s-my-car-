package com.juanca.wheremycar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MarkedRadioDao {

    /**
     * Lista de radios marcados con su última desconexión (si la hay),
     * ordenada por nombre.
     *
     * Room mapea el objeto embebido `RadioWithLast.radio` a las columnas
     * `id`, `address`, `name` (sin prefijo por defecto).
     */
    @Query(
        """
        SELECT r.id,
               r.address,
               r.name,
               (SELECT MAX(e.timestamp) FROM disconnection_events e
                 WHERE e.radioAddress = r.address) AS lastDisconnection
        FROM marked_radios r
        ORDER BY r.name COLLATE NOCASE
        """,
    )
    fun observeAllWithLast(): Flow<List<RadioWithLast>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(radio: MarkedRadio): Long

    @Query("SELECT * FROM marked_radios WHERE address = :address")
    suspend fun byAddress(address: String): MarkedRadio?

    @Query("SELECT COUNT(*) FROM marked_radios")
    suspend fun count(): Int

    @Query("DELETE FROM marked_radios WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE marked_radios SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)
}
