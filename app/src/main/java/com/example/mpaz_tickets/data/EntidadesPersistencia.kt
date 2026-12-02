package com.example.mpaz_tickets.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "usuarios")
data class UsuarioEntity(
    @PrimaryKey val id: String,
    val nombre: String,
    val correo: String,
    val contrasenia: String,
    val rol: String
)

@Entity(tableName = "auditoria")
data class AuditoriaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fechaHora: String,
    val usuario: String,
    val accion: String,
    val detalle: String
)

/** Copia local (caché) de un espacio del servidor. `tipo` = nombre del enum TipoEspacio. */
@Entity(tableName = "espacios")
data class EspacioEntity(
    @PrimaryKey val tipo: String,
    val descripcion: String,
    val ubicacion: String,
    val capacidad: Int,
    val estado: String
)
