package com.example.mpaz_tickets

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.mpaz_tickets.model.RolUsuario
import com.example.mpaz_tickets.model.ReservaViewModel
import com.example.mpaz_tickets.ui.*
import com.example.mpaz_tickets.ui.theme.MPAZ_ticketsTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.example.mpaz_tickets.data.AppDatabase
import com.example.mpaz_tickets.data.ReservasRepository
import com.example.mpaz_tickets.network.RetrofitClient
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally



class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La barra superior siempre es de un tono oscuro de la marca,
        // así que los íconos de la barra de estado van siempre claros.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // Almacenamiento local (caché de lo que hay en Neon)
        val db = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "reservas.db"
        ).fallbackToDestructiveMigration().build()

        val repository = ReservasRepository(RetrofitClient.api, db)

        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ReservaViewModel(repository) as T
            }
        }

        val viewModel = ViewModelProvider(this, factory)[ReservaViewModel::class.java]

        setContent {
            MPAZ_ticketsTheme {
                MainApp(viewModel = viewModel)
            }
        }
    }
}

// 1. Se actualizan las rutas para reflejar las "Reservas"
sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Home : Screen("home")
    object CrearReserva : Screen("crear_reserva")
    object MisReservas : Screen("mis_reservas")
    object Catalogo : Screen("catalogo")
    object BloquearEspacio : Screen("bloquear_espacio")
    object AdminDashboard : Screen("admin_dashboard")
    object Historial : Screen("historial")
}

// Navegación de la barra inferior: evita apilar pantallas repetidas y conserva el estado de cada pestaña
private fun NavController.navegarA(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(viewModel: ReservaViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val usuarioActual by viewModel.usuarioActual.collectAsState()

    val mostrarElementosNavegacion = currentRoute != Screen.Login.route && usuarioActual != null

    // Colores de la barra superior: verde azulado de marca  (claro) / verde azulado profundo (oscuro)
    val oscuro = isSystemInDarkTheme()
    val barraFondo = if (oscuro) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    val barraContenido = if (oscuro) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary

    Scaffold(
        topBar = {
            if (mostrarElementosNavegacion) {
                val notificaciones by viewModel.notificaciones.collectAsState()
                var menuNotificacionesExpandido by remember { mutableStateOf(false) }
                val noLeidas = notificaciones.count { !it.leida }

                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = barraFondo,
                        titleContentColor = barraContenido,
                        actionIconContentColor = barraContenido,
                        navigationIconContentColor = barraContenido
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // El logo tiene fondo blanco: va dentro de una cajita blanca para que se vea intencional
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_mejorado),
                                    contentDescription = "Logo Escritora Marcela Paz",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.padding(2.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "MPAZ Reservas",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    actions = {
                        // Ícono de Notificaciones con Campana y Badge
                        Box {
                            IconButton(onClick = {
                                menuNotificacionesExpandido = true
                                viewModel.marcarNotificacionesComoLeidas()
                            }) {
                                BadgedBox(
                                    badge = {
                                        if (noLeidas > 0) {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                            ) { Text("$noLeidas") }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = "Notificaciones")
                                }
                            }

                            // Menú desplegable con el historial de notificaciones in-app
                            DropdownMenu(
                                expanded = menuNotificacionesExpandido,
                                onDismissRequest = { menuNotificacionesExpandido = false },
                                modifier = Modifier.width(300.dp).heightIn(max = 400.dp)
                            ) {
                                Text(
                                    "Notificaciones",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                                HorizontalDivider()

                                if (notificaciones.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No hay notificaciones", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                        onClick = {}
                                    )
                                } else {
                                    notificaciones.forEach { noti ->
                                        DropdownMenuItem(
                                            text = {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Text(noti.titulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                                    Text(noti.mensaje, style = MaterialTheme.typography.bodySmall)
                                                    Text(noti.fechaHora, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                }
                                            },
                                            onClick = {}
                                        )
                                        HorizontalDivider()
                                    }
                                }
                            }
                        }

                        // Botón de Cerrar Sesión
                        IconButton(onClick = {
                            viewModel.cerrarSesion()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }) {
                            Icon(Icons.Default.ExitToApp, contentDescription = "Cerrar Sesión")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (mostrarElementosNavegacion) {
                // Acento amarillo (lápiz del logo) para el ítem seleccionado
                val coloresItem = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.tertiaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp
                ) {
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Home, contentDescription = "Inicio") },
                        label = { Text("Inicio", maxLines = 1) },
                        selected = currentRoute == Screen.Home.route,
                        colors = coloresItem,
                        onClick = { navController.navegarA(Screen.Home.route) }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Add, contentDescription = "Crear") },
                        label = { Text("Crear", maxLines = 1) },
                        selected = currentRoute == Screen.CrearReserva.route,
                        colors = coloresItem,
                        onClick = { navController.navegarA(Screen.CrearReserva.route) }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.EventAvailable, contentDescription = "Mis Reservas") },
                        label = { Text("Reservas", maxLines = 1) },
                        selected = currentRoute == Screen.MisReservas.route,
                        colors = coloresItem,
                        onClick = { navController.navegarA(Screen.MisReservas.route) }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.MeetingRoom, contentDescription = "Espacios") },
                        label = { Text("Espacios", maxLines = 1) },
                        selected = currentRoute == Screen.Catalogo.route,
                        colors = coloresItem,
                        onClick = { navController.navegarA(Screen.Catalogo.route) }
                    )

                    if (usuarioActual?.rol == RolUsuario.INSPECTORIA) {
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.SupervisorAccount, contentDescription = "Inspectoría") },
                            // "Inspectoría" no cabía en una línea y se cortaba; "Panel" sí
                            label = { Text("Panel", maxLines = 1) },
                            selected = currentRoute == Screen.AdminDashboard.route,
                            colors = coloresItem,
                            onClick = { navController.navegarA(Screen.AdminDashboard.route) }
                        )
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.History, contentDescription = "Historial") },
                            label = { Text("Historial", maxLines = 1) },
                            selected = currentRoute == Screen.Historial.route,
                            colors = coloresItem,
                            onClick = { navController.navegarA(Screen.Historial.route) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Login.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 8 } },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(300)) },
            popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 8 } }
        ) {
            composable(Screen.Login.route) { LoginScreen(viewModel, navController) }

            // 6. HomeScreen ya NO recibe el parámetro del botón que eliminamos
            composable(Screen.Home.route) { HomeScreen(viewModel) }

            // 7. Llamada a la nueva pantalla CrearReservaScreen
            composable(Screen.CrearReserva.route) {
                CrearReservaScreen(viewModel, onReservaCreada = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                    }
                })
            }

            composable(Screen.BloquearEspacio.route) {
                BloquearEspacioScreen(viewModel) {
                    navController.popBackStack()
                }
            }

            // 8. Llamada a la nueva pantalla MisReservasScreen
            composable(Screen.MisReservas.route) { MisReservasScreen(viewModel) }
            composable(Screen.Catalogo.route) { CatalogoScreen(viewModel) }

            composable(Screen.AdminDashboard.route) {
                AdminDashboardScreen(
                    viewModel,
                    onBloquearEspacio = { navController.navigate(Screen.BloquearEspacio.route) }
                )
            }
            composable(Screen.Historial.route) { HistorialScreen(viewModel) }
        }
    }
}