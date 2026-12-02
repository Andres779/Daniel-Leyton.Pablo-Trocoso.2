package com.example.mpaz_tickets.network

import com.example.mpaz_tickets.model.EstadoReserva
import com.example.mpaz_tickets.model.EspacioDetalle
import com.example.mpaz_tickets.model.EventoAuditoria
import com.example.mpaz_tickets.model.Reserva
import com.example.mpaz_tickets.model.RolUsuario
import com.example.mpaz_tickets.model.TipoEspacio
import com.example.mpaz_tickets.model.Usuario

// ---------------- Peticiones (mismos nombres que los records de Dtos.java) ----------------

data class LoginRequest(val correo: String, val contrasenia: String)

data class CrearUsuarioRequest(
    val actorId: String,
    val nombre: String,
    val correo: String,
    val contrasenia: String,
    val rol: RolUsuario
)

data class CambiarEstadoEspacioRequest(val actorId: String, val estado: String)

data class CrearReservaRequest(
    val solicitanteId: String,
    val espacio: TipoEspacio,
    val motivo: String,
    val fechaReserva: String,
    val horaInicio: String,
    val horaFin: String,
    val actividadEspecifica: String,
    val cursoGrupo: String,
    val cantidadParticipantes: Int
)

data class CambiarEstadoReservaRequest(
    val actorId: String,
    val nuevoEstado: EstadoReserva,
    val justificacion: String?
)

data class BloqueoRequest(
    val actorId: String,
    val espacio: TipoEspacio,
    val fechaReserva: String,
    val horaInicio: String,
    val horaFin: String,
    val motivo: String
)

data class AuditoriaRequest(val usuario: String, val accion: String, val detalle: String)

// ---------------- Respuestas ----------------

/** La API nunca envía la contraseña. */
data class UsuarioDto(val id: String, val nombre: String, val correo: String, val rol: RolUsuario) {
    fun toUsuario() = Usuario(id = id, nombre = nombre, correo = correo, contrasenia = "", rol = rol)
}

data class EspacioDto(
    val tipo: String,
    val nombre: String?,
    val descripcion: String?,
    val ubicacion: String?,
    val capacidad: Int,
    val estado: String
) {
    /** Devuelve null si el servidor trae un tipo que esta versión de la app no conoce. */
    fun toEspacioDetalle(): EspacioDetalle? {
        val tipoEspacio = TipoEspacio.values().find { it.name == tipo } ?: return null
        return EspacioDetalle(tipoEspacio, descripcion.orEmpty(), ubicacion.orEmpty(), capacidad, estado)
    }
}

data class ReservaDto(
    val id: String,
    val solicitanteId: String,
    val solicitanteNombre: String,
    val espacio: TipoEspacio,
    val motivo: String?,
    val fechaReserva: String,
    val horaInicio: String,
    val horaFin: String,
    val estado: EstadoReserva,
    val fechaSolicitud: String,
    val actividadEspecifica: String?,
    val cursoGrupo: String?,
    val cantidadParticipantes: Int
) {
    fun toReserva() = Reserva(
        id = id,
        solicitanteId = solicitanteId,
        solicitanteNombre = solicitanteNombre,
        espacio = espacio,
        motivo = motivo.orEmpty(),
        fechaReserva = fechaReserva,
        horaInicio = horaInicio,
        horaFin = horaFin,
        estado = estado,
        fechaSolicitud = fechaSolicitud,
        actividadEspecifica = actividadEspecifica.orEmpty(),
        cursoGrupo = cursoGrupo.orEmpty(),
        cantidadParticipantes = cantidadParticipantes
    )
}

data class AuditoriaDto(
    val id: Long,
    val fechaHora: String,
    val usuario: String,
    val accion: String,
    val detalle: String?
) {
    fun toEvento() = EventoAuditoria(
        id = id.toString(), fechaHora = fechaHora, usuario = usuario, accion = accion, detalle = detalle.orEmpty()
    )
}
