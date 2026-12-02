package com.example.mpaz_tickets.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Endpoints del microservicio Spring Boot (reservasapi). */
interface ApiService {

    // ---- Auth / usuarios ----
    @POST("api/auth/login")
    suspend fun login(@Body req: LoginRequest): UsuarioDto

    @GET("api/usuarios")
    suspend fun usuarios(): List<UsuarioDto>

    @POST("api/usuarios")
    suspend fun crearUsuario(@Body req: CrearUsuarioRequest): UsuarioDto

    @DELETE("api/usuarios/{id}")
    suspend fun eliminarUsuario(@Path("id") id: String, @Query("actorId") actorId: String)

    // ---- Espacios ----
    @GET("api/espacios")
    suspend fun espacios(): List<EspacioDto>

    @PATCH("api/espacios/{tipo}/estado")
    suspend fun cambiarEstadoEspacio(
        @Path("tipo") tipo: String,
        @Body req: CambiarEstadoEspacioRequest
    ): EspacioDto

    // ---- Reservas ----
    @GET("api/reservas")
    suspend fun reservas(@Query("solicitanteId") solicitanteId: String? = null): List<ReservaDto>

    @POST("api/reservas")
    suspend fun crearReserva(@Body req: CrearReservaRequest): ReservaDto

    @PATCH("api/reservas/{id}/estado")
    suspend fun cambiarEstadoReserva(
        @Path("id") id: String,
        @Body req: CambiarEstadoReservaRequest
    ): ReservaDto

    @POST("api/reservas/bloqueos")
    suspend fun bloquear(@Body req: BloqueoRequest): ReservaDto

    // ---- Auditoría ----
    @GET("api/auditoria")
    suspend fun auditoria(): List<AuditoriaDto>

    @POST("api/auditoria")
    suspend fun registrarAuditoria(@Body req: AuditoriaRequest): AuditoriaDto
}
