package com.example.mpaz_tickets.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
@JvmSuppressWildcards
interface EspaciosDao {
    @Query("SELECT * FROM espacios")
    fun listar(): Flow<List<EspacioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodos(espacios: List<EspacioEntity>): List<Long>

    // Solo para refrescar la caché con lo que devuelve el servidor
    @Query("DELETE FROM espacios")
    suspend fun vaciarCache(): Int
}
