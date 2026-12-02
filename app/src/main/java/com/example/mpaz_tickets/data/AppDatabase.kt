package com.example.mpaz_tickets.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Almacenamiento local: copia (caché) de lo que guarda el servidor en Neon.
 * Si cambia el esquema se recrea sola y se vuelve a llenar desde la API.
 */
@Database(
    entities = [
        SolicitudReserva::class,
        UsuarioEntity::class,
        AuditoriaEntity::class,
        EspacioEntity::class
    ],
    version = 4
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reservasDao(): ReservasDao
    abstract fun usuariosDao(): UsuariosDao
    abstract fun auditoriaDao(): AuditoriaDao
    abstract fun espaciosDao(): EspaciosDao
}
