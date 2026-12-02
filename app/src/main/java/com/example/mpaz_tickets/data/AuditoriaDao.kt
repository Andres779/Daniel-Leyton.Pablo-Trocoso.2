package com.example.mpaz_tickets.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
@JvmSuppressWildcards
interface AuditoriaDao {
    @Query("SELECT * FROM auditoria ORDER BY id DESC")
    fun listar(): Flow<List<AuditoriaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodos(eventos: List<AuditoriaEntity>): List<Long>

    // Solo para refrescar la caché con lo que devuelve el servidor (no hay botón de borrar historial)
    @Query("DELETE FROM auditoria")
    suspend fun vaciarCache(): Int
}
