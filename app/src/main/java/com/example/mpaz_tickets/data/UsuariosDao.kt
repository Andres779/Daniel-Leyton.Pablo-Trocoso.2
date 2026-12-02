package com.example.mpaz_tickets.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
@JvmSuppressWildcards
interface UsuariosDao {
    @Query("SELECT * FROM usuarios")
    fun listar(): Flow<List<UsuarioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodos(usuarios: List<UsuarioEntity>): List<Long>

    // Solo para refrescar la caché con lo que devuelve el servidor
    @Query("DELETE FROM usuarios")
    suspend fun vaciarCache(): Int
}
