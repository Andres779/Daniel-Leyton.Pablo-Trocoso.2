package com.example.mpaz_tickets.model

import android.content.Intent
import android.graphics.Bitmap
import android.provider.CalendarContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mpaz_tickets.data.ReservasRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReservaViewModel(private val repository: ReservasRepository) : ViewModel() {

    // 1. ESTADOS Y FLUJOS (se llenan desde Room, que se sincroniza con la API Spring Boot)
    private val _usuarios = MutableStateFlow<List<Usuario>>(emptyList())
    val usuarios: StateFlow<List<Usuario>> = _usuarios.asStateFlow()

    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual.asStateFlow()

    private val _reservas = MutableStateFlow<List<Reserva>>(emptyList())
    val reservas: StateFlow<List<Reserva>> = _reservas.asStateFlow()

    private val _historial = MutableStateFlow<List<EventoAuditoria>>(emptyList())
    val historial: StateFlow<List<EventoAuditoria>> = _historial.asStateFlow()

    private val _espaciosDetalle = MutableStateFlow<List<EspacioDetalle>>(emptyList())
    val espaciosDetalle: StateFlow<List<EspacioDetalle>> = _espaciosDetalle.asStateFlow()

    // Último error de una acción sin pantalla de resultado (opcional: mostrarlo en un Snackbar)
    private val _mensajeError = MutableStateFlow<String?>(null)
    val mensajeError: StateFlow<String?> = _mensajeError.asStateFlow()

    fun limpiarMensajeError() {
        _mensajeError.value = null
    }

    // Las notificaciones siguen siendo locales (la API no las maneja)
    private val _notificacionesInternas = MutableStateFlow<List<NotificacionConDestino>>(emptyList())

    val notificaciones: StateFlow<List<Notificacion>> = combine(_usuarioActual, _notificacionesInternas) { usuario, listaNotis ->
        if (usuario == null) {
            emptyList()
        } else if (usuario.rol == RolUsuario.INSPECTORIA) {
            listaNotis.filter { it.destinatarioId == usuario.id || it.esGlobalInspectoria }.map { it.notificacion }
        } else {
            listaNotis.filter { it.destinatarioId == usuario.id }.map { it.notificacion }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // --- ESTADO PARA LA CÁMARA ---
    private val _fotoEvidencia = MutableStateFlow<Bitmap?>(null)
    val fotoEvidencia: StateFlow<Bitmap?> = _fotoEvidencia.asStateFlow()

    // 2. CARGA DE DATOS DESDE LA API
    init {
        // La pantalla siempre lee de Room (almacenamiento local)...
        viewModelScope.launch { repository.observarUsuarios().collect { _usuarios.value = it } }
        viewModelScope.launch { repository.observarReservas().collect { _reservas.value = it } }
        viewModelScope.launch { repository.observarHistorial().collect { _historial.value = it } }
        viewModelScope.launch { repository.observarEspacios().collect { _espaciosDetalle.value = it } }
        // ...y se refresca desde Neon (vía Spring Boot) al abrir la app
        recargarTodo()
    }

    fun recargarTodo() {
        viewModelScope.launch { cargarEspacios() }
        viewModelScope.launch { cargarUsuarios() }
        viewModelScope.launch { cargarReservas() }
        viewModelScope.launch { cargarHistorial() }
    }

    private suspend fun cargarUsuarios() {
        // Si falla (sin conexión), se siguen mostrando los datos guardados en Room
        repository.sincronizarUsuarios().onFailure { _mensajeError.value = it.message }
    }

    private suspend fun cargarReservas() {
        // Si falla (sin conexión), se siguen mostrando los datos guardados en Room
        repository.sincronizarReservas().onFailure { _mensajeError.value = it.message }
    }

    private suspend fun cargarHistorial() {
        // Si falla (sin conexión), se siguen mostrando los datos guardados en Room
        repository.sincronizarHistorial().onFailure { _mensajeError.value = it.message }
    }

    private suspend fun cargarEspacios() {
        // Si falla (sin conexión), se siguen mostrando los datos guardados en Room
        repository.sincronizarEspacios().onFailure { _mensajeError.value = it.message }
    }

    // 3. AUTENTICACIÓN Y SESIÓN
    /** onResultado recibe null si el login fue exitoso, o el mensaje de error. */
    fun iniciarSesion(correo: String, contrasenia: String, onResultado: (String?) -> Unit) {
        viewModelScope.launch {
            repository.iniciarSesion(correo, contrasenia)
                .onSuccess { user ->
                    _usuarioActual.value = user
                    cargarReservas()
                    cargarHistorial() // el servidor registró el Login
                    onResultado(null)
                }
                .onFailure { onResultado(it.message ?: "No se pudo iniciar sesión") }
        }
    }

    fun cerrarSesion() {
        registrarEventoApp("Logout", "Usuario ${_usuarioActual.value?.nombre} cerró sesión")
        _usuarioActual.value = null
    }

    // 4. GESTIÓN DE USUARIOS (valida el servidor: dominio, correo repetido, permisos)
    /** onResultado recibe "Éxito" o el mensaje de error. */
    fun crearUsuario(
        nombre: String,
        correo: String,
        rol: RolUsuario,
        contrasenia: String,
        onResultado: (String) -> Unit
    ) {
        val actor = _usuarioActual.value ?: run { onResultado("Debes iniciar sesión."); return }
        viewModelScope.launch {
            repository.crearUsuario(actor.id, nombre, correo, contrasenia, rol)
                .onSuccess {
                    cargarUsuarios()
                    cargarHistorial()
                    onResultado("Éxito")
                }
                .onFailure { onResultado(it.message ?: "No se pudo crear el usuario") }
        }
    }

    fun eliminarUsuario(idUsuario: String) {
        val actor = _usuarioActual.value ?: return
        viewModelScope.launch {
            repository.eliminarUsuario(actor.id, idUsuario)
                .onSuccess {
                    cargarUsuarios()
                    cargarHistorial()
                }
                .onFailure { _mensajeError.value = it.message }
        }
    }

    // 5. RESERVAS Y BLOQUEOS
    fun obtenerReservasFiltradas(): List<Reserva> {
        val usuario = _usuarioActual.value
        val listaReservas = _reservas.value
        return if (usuario?.rol == RolUsuario.AUTORIZADO) {
            listaReservas.filter { it.solicitanteId == usuario.id }
        } else {
            listaReservas
        }
    }

    fun obtenerReservasPersonales(): List<Reserva> {
        val usuario = _usuarioActual.value
        val listaReservas = _reservas.value
        return if (usuario != null) {
            listaReservas.filter { it.solicitanteId == usuario.id }
        } else {
            emptyList()
        }
    }

    /** onResultado recibe "Éxito" o el mensaje de error del servidor (capacidad, 24 h, choque de horario...). */
    fun crearReserva(
        espacio: TipoEspacio,
        motivo: String,
        fechaReserva: String,
        horaInicio: String,
        horaFin: String,
        actividadEspecifica: String,
        cursoGrupo: String,
        cantidadParticipantesStr: String,
        onResultado: (String) -> Unit
    ) {
        val usuario = _usuarioActual.value ?: run { onResultado("Debes iniciar sesión."); return }
        val cantidad = cantidadParticipantesStr.toIntOrNull() ?: 0

        viewModelScope.launch {
            repository.crearReserva(
                usuario.id, espacio, motivo, fechaReserva, horaInicio, horaFin,
                actividadEspecifica, cursoGrupo, cantidad
            )
                .onSuccess {
                    cargarReservas()
                    cargarHistorial()
                    _usuarios.value.filter { it.rol == RolUsuario.INSPECTORIA }.forEach { inspector ->
                        agregarNotificacion(
                            destinatarioId = inspector.id,
                            titulo = "Nueva Solicitud Pendiente",
                            mensaje = "${usuario.nombre} solicitó '${espacio.displayName}' para el $fechaReserva ($cantidad part.).",
                            esGlobal = true
                        )
                    }
                    onResultado("Éxito")
                }
                .onFailure { onResultado(it.message ?: "No se pudo crear la reserva") }
        }
    }

    fun actualizarEstado(reservaId: String, nuevoEstado: EstadoReserva, justificacion: String = "") {
        val actor = _usuarioActual.value ?: return
        val reservaAfectada = _reservas.value.find { it.id == reservaId } ?: return

        viewModelScope.launch {
            repository.cambiarEstadoReserva(reservaId, actor.id, nuevoEstado, justificacion)
                .onSuccess {
                    cargarReservas()
                    cargarHistorial()

                    val titulo = when (nuevoEstado) {
                        EstadoReserva.APROBADA -> "¡Reserva Aprobada!"
                        EstadoReserva.RECHAZADA -> "Reserva Rechazada"
                        EstadoReserva.CANCELADA -> "Reserva Cancelada"
                        else -> "Actualización de Reserva"
                    }
                    var mensaje = "Tu solicitud para '${reservaAfectada.espacio.displayName}' el ${reservaAfectada.fechaReserva} ha sido ${nuevoEstado.displayName.lowercase()}."
                    if (justificacion.isNotBlank()) mensaje += " Motivo: $justificacion"

                    agregarNotificacion(
                        destinatarioId = reservaAfectada.solicitanteId,
                        titulo = titulo,
                        mensaje = mensaje,
                        esGlobal = false
                    )
                }
                .onFailure { _mensajeError.value = it.message }
        }
    }

    fun bloquearEspacio(espacio: TipoEspacio, fecha: String, horaInicio: String, horaFin: String, motivo: String) {
        val usuario = _usuarioActual.value
        if (usuario?.rol != RolUsuario.INSPECTORIA) return

        viewModelScope.launch {
            repository.bloquearEspacio(usuario.id, espacio, fecha, horaInicio, horaFin, motivo)
                .onSuccess {
                    cargarReservas()
                    cargarHistorial()
                }
                .onFailure { _mensajeError.value = it.message }
        }
    }

    // 6. NOTIFICACIONES IN-APP (locales)
    private fun agregarNotificacion(destinatarioId: String, titulo: String, mensaje: String, esGlobal: Boolean) {
        val fechaHoraActual = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        val nuevaNoti = Notificacion(
            id = System.currentTimeMillis().toString() + "_" + (0..999).random(),
            titulo = titulo,
            mensaje = mensaje,
            fechaHora = fechaHoraActual,
            leida = false
        )
        val itemConDestino = NotificacionConDestino(
            destinatarioId = destinatarioId,
            esGlobalInspectoria = esGlobal,
            notificacion = nuevaNoti
        )
        _notificacionesInternas.value = listOf(itemConDestino) + _notificacionesInternas.value
    }

    fun marcarNotificacionesComoLeidas() {
        val usuario = _usuarioActual.value ?: return
        _notificacionesInternas.value = _notificacionesInternas.value.map { item ->
            val esParaUsuario = item.destinatarioId == usuario.id || (usuario.rol == RolUsuario.INSPECTORIA && item.esGlobalInspectoria)
            if (esParaUsuario) {
                item.copy(notificacion = item.notificacion.copy(leida = true))
            } else {
                item
            }
        }
    }

    // 7. AUDITORÍA: el servidor registra Login, reservas, usuarios y espacios.
    // Solo la app envía los eventos que el servidor no ve (Logout y Evidencia fotográfica).
    private fun registrarEventoApp(accion: String, detalle: String) {
        // El nombre se lee ANTES de lanzar la corrutina: en cerrarSesion() la sesión se cierra enseguida.
        val nombre = _usuarioActual.value?.nombre ?: "Sistema"
        viewModelScope.launch { repository.registrarEvento(nombre, accion, detalle) }
    }

    // 8. ESPACIOS (solo Inspectoría; el servidor valida y registra el estado anterior en la auditoría)
    fun actualizarEstadoEspacio(tipo: TipoEspacio, nuevoEstado: String) {
        val actor = _usuarioActual.value ?: return
        val estadoAnterior = _espaciosDetalle.value.find { it.tipo == tipo }?.estado
        if (estadoAnterior == nuevoEstado) return // sin cambio real

        viewModelScope.launch {
            repository.cambiarEstadoEspacio(actor.id, tipo, nuevoEstado)
                .onSuccess {
                    cargarEspacios()
                    cargarHistorial()
                }
                .onFailure { _mensajeError.value = it.message }
        }
    }

    // --- 9. RECURSOS NATIVOS ---
    fun guardarFotoEvidencia(bitmap: Bitmap?) {
        _fotoEvidencia.value = bitmap
        if (bitmap != null) {
            registrarEventoApp("Evidencia Fotográfica", "Se capturó una imagen del estado del recinto")
        }
    }

    fun limpiarFotoEvidencia() {
        _fotoEvidencia.value = null
    }

    fun obtenerIntentCalendarioNativo(
        espacioNombre: String,
        actividad: String,
        motivo: String,
        fecha: String,
        horaInicio: String,
        horaFin: String
    ): Intent {
        val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val inicio = formato.parse("$fecha $horaInicio")?.time ?: System.currentTimeMillis()
        val fin = formato.parse("$fecha $horaFin")?.time ?: (inicio + 60 * 60 * 1000)

        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Reserva: $espacioNombre")
            putExtra(CalendarContract.Events.DESCRIPTION, "Actividad: $actividad\nMotivo: $motivo")
            putExtra(CalendarContract.Events.EVENT_LOCATION, espacioNombre)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, inicio)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, fin)
        }
    }
}

data class NotificacionConDestino(
    val destinatarioId: String,
    val esGlobalInspectoria: Boolean,
    val notificacion: Notificacion
)
