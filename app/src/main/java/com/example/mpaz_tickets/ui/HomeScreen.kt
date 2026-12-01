package com.example.mpaz_tickets.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.mpaz_tickets.model.EstadoReserva
import com.example.mpaz_tickets.model.RolUsuario
import com.example.mpaz_tickets.model.ReservaViewModel
import com.example.mpaz_tickets.ui.theme.ColorAprobada
import com.example.mpaz_tickets.ui.theme.ColorCancelada
import com.example.mpaz_tickets.ui.theme.ColorPendiente
import com.example.mpaz_tickets.ui.theme.ColorRechazada

fun colorDeEstado(estado: EstadoReserva): Color = when (estado) {
    EstadoReserva.PENDIENTE -> ColorPendiente
    EstadoReserva.APROBADA -> ColorAprobada
    EstadoReserva.RECHAZADA -> ColorRechazada
    else -> ColorCancelada
}

@Composable
fun HomeScreen(
    viewModel: ReservaViewModel
    // Eliminamos el onCrearSolicitudClick para evitar errores de UI
) {
    val reservasGlobales by viewModel.reservas.collectAsState()
    val usuarioActual by viewModel.usuarioActual.collectAsState()

    // Filtramos las reservas según el rol del usuario
    val reservas = remember(reservasGlobales, usuarioActual) {
        viewModel.obtenerReservasPersonales()
    }

    val total = reservas.size
    val pendientes = reservas.count { it.estado == EstadoReserva.PENDIENTE }
    val aprobadas = reservas.count { it.estado == EstadoReserva.APROBADA }
    val rechazadas = reservas.count { it.estado == EstadoReserva.RECHAZADA }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Se añade el nombre del usuario al mensaje de bienvenida
            val nombreUsuario = usuarioActual?.nombre ?: "Usuario"
            Text(
                "¡Hola, $nombreUsuario!",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Aquí tienes un resumen de tus reservas.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tarjetas de métricas: una por estado, repartidas en partes iguales
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard("Total", total.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            MetricCard("Pendientes", pendientes.toString(), ColorPendiente, Modifier.weight(1f))
            MetricCard("Aprobadas", aprobadas.toString(), ColorAprobada, Modifier.weight(1f))
            MetricCard("Rechazadas", rechazadas.toString(), ColorRechazada, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            "Tus últimas reservas",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reservas.isEmpty()) {
                item { EstadoVacioReservas() }
            }

            items(reservas.take(5)) { reserva ->
                val colorEstado = colorDeEstado(reserva.estado)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        // Franja lateral con el color del estado
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight()
                                .background(colorEstado)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                // Espacio (con el ID)
                                Text(
                                    "${reserva.id} - ${reserva.espacio.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                // Curso
                                Text(
                                    "Curso: ${reserva.cursoGrupo}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                // Actividad
                                Text(
                                    "Actividad: ${reserva.actividadEspecifica}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                // Fecha y horario
                                Text(
                                    "${reserva.fechaReserva} (${reserva.horaInicio} - ${reserva.horaFin})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                // Motivo
                                Text(
                                    "Motivo: ${reserva.motivo}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            EstadoPill(reserva.estado.displayName, colorEstado)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    count: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier.width(85.dp)
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.16f))
    ) {
        // Barrita superior con el color del estado
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(accent)
        )
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                count,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun EstadoPill(texto: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.18f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(color, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                texto,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EstadoVacioReservas() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                Icons.Default.EventAvailable,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "Aún no tienes reservas",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Toca «Crear» abajo para solicitar un espacio.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}