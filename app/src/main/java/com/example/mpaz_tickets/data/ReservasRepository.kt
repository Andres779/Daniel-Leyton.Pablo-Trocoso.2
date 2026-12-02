package com.example.mpaz_tickets.data

import com.example.mpaz_tickets.model.EspacioDetalle
import com.example.mpaz_tickets.model.EstadoReserva
import com.example.mpaz_tickets.model.EventoAuditoria
import com.example.mpaz_tickets.model.Reserva
import com.example.mpaz_tickets.model.RolUsuario
import com.example.mpaz_tickets.model.TipoEspacio
import com.example.mpaz_tickets.model.Usuario
import androidx.room.withTransaction
import com.example.mpaz_tickets.network.ApiService
import com.example.mpaz_tickets.network.AuditoriaRequest
import com.example.mpaz_tickets.network.BloqueoRequest
import com.example.mpaz_tickets.network.CambiarEstadoEspacioRequest
import com.example.mpaz_tickets.network.CambiarEstadoReservaRequest
import com.example.mpaz_tickets.network.CrearReservaRequest
import com.example.mpaz_tickets.network.CrearUsuarioRequest
import com.example.mpaz_tickets.network.LoginRequest
import com.google.gson.JsonParser
import retrofit2.HttpException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Único punto de acceso a datos.
 *  - Neon (vía Spring Boot) es la fuente de verdad: las reglas de negocio las valida el servidor
 *    y, cuando algo falla, el Result trae su mensaje ({"mensaje": "..."}).
 *  - Room es el almacenamiento local: la pantalla siempre lee de Room, y `sincronizar...()`
 *    lo refresca con lo que devuelve la API. Si no hay conexión se siguen viendo los últimos datos.
 */
class ReservasRepository(private val api: ApiService, private val db: AppDatabase) {

    // ---------- Lectura local (Room) ----------
    fun observarUsuarios(): Flow<List<Usuario>> =
        db.usuariosDao().listar().map { lista -> lista.map { it.toUsuario() } }

    fun observarReservas(): Flow<List<Reserva>> =
        db.reservasDao().listar().map { lista -> lista.map { it.toReserva() } }

    fun observarHistorial(): Flow<List<EventoAuditoria>> =
        db.auditoriaDao().listar().map { lista -> lista.map { it.toEvento() } }

    fun observarEspacios(): Flow<List<EspacioDetalle>> =
        db.espaciosDao().listar().map { lista ->
            lista.mapNotNull { it.toEspacioDetalle() }.sortedBy { it.tipo.ordinal }
        }

    // ---------- Sincronización API -> Room ----------
    suspend fun sincronizarUsuarios(): Result<Unit> = llamar {
        val lista = api.usuarios().map { it.toUsuario().toEntity() }
        db.withTransaction {
            db.usuariosDao().vaciarCache()
            db.usuariosDao().insertarTodos(lista)
        }
        Unit
    }

    suspend fun sincronizarReservas(): Result<Unit> = llamar {
        val lista = api.reservas().map { it.toReserva().toEntity() }
        db.withTransaction {
            db.reservasDao().vaciarCache()
            db.reservasDao().insertarTodas(lista)
        }
        Unit
    }

    suspend fun sincronizarHistorial(): Result<Unit> = llamar {
        val lista = api.auditoria().map { it.toEntity() }
        db.withTransaction {
            db.auditoriaDao().vaciarCache()
            db.auditoriaDao().insertarTodos(lista)
        }
        Unit
    }

    suspend fun sincronizarEspacios(): Result<Unit> = llamar {
        val lista = api.espacios().mapNotNull { it.toEspacioDetalle()?.toEntity() }
        db.withTransaction {
            db.espaciosDao().vaciarCache()
            db.espaciosDao().insertarTodos(lista)
        }
        Unit
    }

    // ---------- Auth / usuarios ----------
    suspend fun iniciarSesion(correo: String, contrasenia: String): Result<Usuario> =
        llamar { api.login(LoginRequest(correo.trim(), contrasenia)).toUsuario() }

    suspend fun crearUsuario(
        actorId: String, nombre: String, correo: String, contrasenia: String, rol: RolUsuario
    ): Result<Usuario> =
        llamar { api.crearUsuario(CrearUsuarioRequest(actorId, nombre, correo, contrasenia, rol)).toUsuario() }

    suspend fun eliminarUsuario(actorId: String, idUsuario: String): Result<Unit> =
        llamar { api.eliminarUsuario(idUsuario, actorId) }

    // ---------- Espacios ----------
    suspend fun cambiarEstadoEspacio(actorId: String, tipo: TipoEspacio, estado: String): Result<Unit> =
        llamar { api.cambiarEstadoEspacio(tipo.name, CambiarEstadoEspacioRequest(actorId, estado)); Unit }

    // ---------- Reservas ----------
    suspend fun crearReserva(
        solicitanteId: String,
        espacio: TipoEspacio,
        motivo: String,
        fechaReserva: String,
        horaInicio: String,
        horaFin: String,
        actividadEspecifica: String,
        cursoGrupo: String,
        cantidadParticipantes: Int
    ): Result<Reserva> = llamar {
        api.crearReserva(
            CrearReservaRequest(
                solicitanteId, espacio, motivo, fechaReserva, horaInicio, horaFin,
                actividadEspecifica, cursoGrupo, cantidadParticipantes
            )
        ).toReserva()
    }

    suspend fun cambiarEstadoReserva(
        reservaId: String, actorId: String, nuevoEstado: EstadoReserva, justificacion: String
    ): Result<Reserva> = llamar {
        api.cambiarEstadoReserva(
            reservaId,
            CambiarEstadoReservaRequest(actorId, nuevoEstado, justificacion.ifBlank { null })
        ).toReserva()
    }

    suspend fun bloquearEspacio(
        actorId: String, espacio: TipoEspacio, fecha: String, horaInicio: String, horaFin: String, motivo: String
    ): Result<Reserva> =
        llamar { api.bloquear(BloqueoRequest(actorId, espacio, fecha, horaInicio, horaFin, motivo)).toReserva() }

    // ---------- Auditoría ----------
    /** Solo para eventos que genera la app (Logout, Evidencia fotográfica); el servidor pone la fecha. */
    suspend fun registrarEvento(usuario: String, accion: String, detalle: String): Result<Unit> =
        llamar { api.registrarAuditoria(AuditoriaRequest(usuario, accion, detalle)); Unit }

    // ---------- Manejo de errores ----------
    private suspend fun <T> llamar(bloque: suspend () -> T): Result<T> = try {
        Result.success(bloque())
    } catch (e: HttpException) {
        Result.failure(Exception(mensajeDelServidor(e)))
    } catch (e: IOException) {
        Result.failure(Exception("No se pudo conectar con el servidor. Revisa tu conexión."))
    }

    private fun mensajeDelServidor(e: HttpException): String = try {
        val cuerpo = e.response()?.errorBody()?.string().orEmpty()
        JsonParser.parseString(cuerpo).asJsonObject.get("mensaje").asString
    } catch (_: Exception) {
        "Error del servidor (${e.code()})"
    }

    // ---------- Conversiones modelo <-> Room ----------
    private fun Usuario.toEntity() = UsuarioEntity(
        id = id, nombre = nombre, correo = correo, contrasenia = "", rol = rol.name // la contraseña nunca se guarda
    )

    private fun UsuarioEntity.toUsuario() = Usuario(
        id = id, nombre = nombre, correo = correo, contrasenia = "", rol = RolUsuario.valueOf(rol)
    )

    private fun EspacioDetalle.toEntity() = EspacioEntity(
        tipo = tipo.name, descripcion = descripcion, ubicacion = ubicacion, capacidad = capacidad, estado = estado
    )

    private fun EspacioEntity.toEspacioDetalle(): EspacioDetalle? {
        val t = TipoEspacio.values().find { it.name == tipo } ?: return null
        return EspacioDetalle(t, descripcion, ubicacion, capacidad, estado)
    }

    private fun com.example.mpaz_tickets.network.AuditoriaDto.toEntity() = AuditoriaEntity(
        id = id, fechaHora = fechaHora, usuario = usuario, accion = accion, detalle = detalle.orEmpty()
    )

    private fun AuditoriaEntity.toEvento() = EventoAuditoria(
        id = id.toString(), fechaHora = fechaHora, usuario = usuario, accion = accion, detalle = detalle
    )

    private fun Reserva.toEntity(): SolicitudReserva {
        val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val inicio = formato.parse("$fechaReserva $horaInicio")?.time ?: 0L
        return SolicitudReserva(
            id = id, solicitanteId = solicitanteId, solicitanteNombre = solicitanteNombre,
            espacio = espacio.name, motivo = motivo, fechaReserva = fechaReserva,
            horaInicio = horaInicio, horaFin = horaFin, estado = estado.name,
            fechaSolicitud = fechaSolicitud, actividadEspecifica = actividadEspecifica,
            cursoGrupo = cursoGrupo, cantidadParticipantes = cantidadParticipantes,
            fechaHoraInicio = inicio
        )
    }

    private fun SolicitudReserva.toReserva() = Reserva(
        id = id, solicitanteId = solicitanteId, solicitanteNombre = solicitanteNombre,
        espacio = TipoEspacio.valueOf(espacio), motivo = motivo, fechaReserva = fechaReserva,
        horaInicio = horaInicio, horaFin = horaFin, estado = EstadoReserva.valueOf(estado),
        fechaSolicitud = fechaSolicitud, actividadEspecifica = actividadEspecifica,
        cursoGrupo = cursoGrupo, cantidadParticipantes = cantidadParticipantes
    )
}
