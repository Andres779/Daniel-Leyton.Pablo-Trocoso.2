package com.example.mpaz_tickets.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.mpaz_tickets.model.EstadoReserva
import com.example.mpaz_tickets.model.ReservaViewModel

// Cuántos registros se muestran de una vez; cada "Mostrar más" agrega otros tantos
private const val TAMANO_PAGINA = 20

/** Cambio de estado leído desde el texto de auditoría. */
private data class CambioEstado(
    val reservaId: String,
    val anterior: EstadoReserva,
    val nuevo: EstadoReserva,
    val motivo: String?
)

// Formato que escribe ReservaViewModel.actualizarEstado():
// "Estado de RES-1234 cambió de Pendiente a Aprobada. Motivo: ..."
private val patronCambioEstado =
    Regex("""^Estado de (\S+) cambió de (\w+) a (\w+)(?:\. Motivo: (.*))?$""", RegexOption.DOT_MATCHES_ALL)

/** Devuelve null si el detalle no tiene ese formato (p. ej. registros antiguos "cambió a X"). */
private fun parsearCambioEstado(detalle: String): CambioEstado? {
    val m = patronCambioEstado.find(detalle) ?: return null
    val anterior = EstadoReserva.values().find { it.displayName == m.groupValues[2] } ?: return null
    val nuevo = EstadoReserva.values().find { it.displayName == m.groupValues[3] } ?: return null
    return CambioEstado(m.groupValues[1], anterior, nuevo, m.groups[4]?.value)
}

@Composable
fun HistorialScreen(viewModel: ReservaViewModel) {
    val historial by viewModel.historial.collectAsState()

    // Paginación: se recuerda aunque se rote la pantalla
    var cantidadVisible by rememberSaveable { mutableStateOf(TAMANO_PAGINA) }
    val visibles = historial.take(cantidadVisible)
    val restantes = historial.size - visibles.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Títulos sin el botón de limpiar
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                "Historial de Auditoría",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Registro cronológico de acciones.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (historial.isEmpty()) {
                item { EstadoVacioHistorial() }
            }

            items(visibles, key = { it.id }) { evento ->
                val cambio = parsearCambioEstado(evento.detalle)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        // Franja lateral con el color del acento de marca
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.tertiary)
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    evento.usuario,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    evento.fechaHora,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // La acción va como etiqueta y el detalle debajo
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    "${evento.accion}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            if (cambio != null) {
                                // Cambio de estado: "Pendiente -> Aprobada"
                                Text(
                                    "Reserva ${cambio.reservaId}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    EstadoPill(cambio.anterior.displayName, colorDeEstado(cambio.anterior))
                                    Icon(
                                        Icons.Default.ArrowForward,
                                        contentDescription = "cambió a",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp)
                                            .size(18.dp)
                                    )
                                    EstadoPill(cambio.nuevo.displayName, colorDeEstado(cambio.nuevo))
                                }
                                if (!cambio.motivo.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Motivo: ${cambio.motivo}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    "${evento.detalle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Al final de la lista: texto para cargar los siguientes registros
            if (restantes > 0) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = { cantidadVisible += TAMANO_PAGINA }) {
                            Text(
                                "Mostrar más ($restantes restantes)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstadoVacioHistorial() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "Aún no hay registros",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Las acciones del sistema aparecerán aquí.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}