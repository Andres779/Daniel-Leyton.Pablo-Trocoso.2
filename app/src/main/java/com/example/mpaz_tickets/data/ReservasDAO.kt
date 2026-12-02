package com.example.mpaz_tickets.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
@JvmSuppressWildcards
interface ReservasDao {
    @Query("SELECT * FROM solicitudes")
    fun listar(): Flow<List<SolicitudReserva>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodas(solicitudes: List<SolicitudReserva>): List<Long>

    // Solo para refrescar la caché con lo que devuelve el servidor
    @Query("DELETE FROM solicitudes")
    suspend fun vaciarCache(): Int
}
