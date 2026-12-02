# MPAZ Reservas

Proyecto desarrollado para el **Colegio Marcela Paz**.

MPAZ Reservas es una aplicación Android que permite gestionar la reserva de los espacios institucionales del colegio (laboratorios, biblioteca, sala sensorial, huerto, etc.). El personal solicita el uso de un recinto y la Inspectoría revisa, aprueba o rechaza cada solicitud, dejando un registro claro de quién hizo cada acción.

El sistema está formado por **dos repositorios**:

| Parte | Descripción | Repositorio |
|---|---|---|
| **App Android** | Cliente móvil en Kotlin y Jetpack Compose | este repositorio |
| **Backend (API REST)** | Microservicio Spring Boot (`reservasapi`) con base de datos PostgreSQL en Neon, desplegado en Render | [Andres779/MPAZ-backend](https://github.com/Andres779/MPAZ-backend) |

---

## Arquitectura

```
┌──────────────────────┐   HTTPS / JSON   ┌───────────────────────────┐        ┌────────────────┐
│  App Android         │ ───────────────► │  Backend Spring Boot      │ ─────► │  Neon          │
│  Compose + MVVM      │ ◄─────────────── │  (reservasapi, Render)    │ ◄───── │  (PostgreSQL)  │
│                      │                  └───────────────────────────┘        └────────────────┘
│  Room (caché local)  │
└──────────────────────┘
```

- **El servidor es la fuente de verdad.** Usuarios, espacios, reservas y auditoría se guardan en Neon. Las reglas de negocio (24 horas de anticipación, capacidad, choques de horario, transiciones de estado, permisos por rol, dominio del correo) las **valida el backend**. La app muestra el mensaje de error que este devuelve (`{"mensaje": "..."}`).
- **Room es una caché local.** Las pantallas leen siempre desde Room, y la app la refresca desde la API al abrirse y después de cada acción. Sin conexión se siguen viendo los últimos datos sincronizados.
- **Contraseñas seguras.** El backend las guarda con hash **BCrypt**, nunca las devuelve en sus respuestas y la app no las almacena en el dispositivo.
- **Primer arranque lento.** El backend (Render) y la base de datos (Neon) usan planes gratuitos que se "duermen" por inactividad, así que la primera petición puede tardar más de un minuto. La app admite hasta 90 segundos de espera.

### Base de datos (Neon / PostgreSQL)

| Tabla | Contenido |
|---|---|
| `usuarios` | id, nombre, correo, contraseña (hash BCrypt), rol |
| `espacios` | tipo, nombre, descripción, ubicación, capacidad, estado |
| `reservas` | id (`RES-xxxx` o `BLOQUEO-xxxx`), solicitante, espacio, fecha, horario, estado, actividad, curso/grupo, participantes, marca de bloqueo |
| `auditoria` | id, fecha y hora, usuario, acción, detalle |

Las tablas se crean automáticamente al primer arranque del backend y se siembran 3 usuarios de prueba y los 7 espacios.

---

## Roles de usuario

| Rol | Descripción | Qué puede hacer |
|---|---|---|
| **Personal Autorizado** (cliente) | Docentes, UTP, Dirección y profesionales PIE o de apoyo | Crear solicitudes de reserva, ver y cancelar sus propias reservas, consultar el catálogo de espacios, agendar en su calendario y tomar fotos de evidencia |
| **Inspectoría** (administrador) | Encargados de la gestión de los recintos | Aprobar, rechazar, cancelar y finalizar reservas, bloquear espacios, gestionar el estado de los espacios, administrar usuarios, revisar el historial de auditoría y registrar evidencia fotográfica |

El acceso se realiza con correo institucional (`@colegiomariapaz.cl`) y contraseña, autenticados contra el backend.

---

## Funcionalidades

### Reservas
- Solicitud de reserva indicando espacio, fecha, bloque horario, actividad específica, curso o grupo, cantidad de participantes y motivo.
- Horarios basados en los **bloques pedagógicos de 45 minutos** del colegio.
- Validaciones (las hace el backend; la app además limita el selector de fecha a partir de mañana):
  - La reserva debe solicitarse con **al menos 24 horas de anticipación** (según la hora de Chile, `America/Santiago`).
  - La cantidad de participantes no puede superar la **capacidad máxima** del espacio.
  - No se permite reservar un espacio que ya tiene una reserva pendiente o aprobada, o un bloqueo, que se solape en el mismo horario.
- Estados de la reserva: **Pendiente, Aprobada, Rechazada, Finalizada y Cancelada**, con transiciones controladas:

  | Estado actual | Puede pasar a |
  |---|---|
  | Pendiente | Aprobada, Rechazada, Cancelada |
  | Aprobada | Finalizada, Cancelada |
  | Rechazada / Finalizada / Cancelada | — (estados finales) |

- Cada reserva recibe un número identificador, por ejemplo `RES-8156`.
- **Rechazar** una reserva exige una **justificación**. Al cancelar, la justificación es opcional; si se ingresa, se guarda y se informa al solicitante.
- El personal autorizado solo puede **cancelar sus propias reservas** (pendientes o aprobadas), con confirmación previa. Los demás cambios de estado son exclusivos de Inspectoría.

### Bloqueo de espacios
Inspectoría puede **bloquear un recinto** en una fecha y horario indicando el motivo (por ejemplo, mantenimiento o actividad institucional). El bloqueo se guarda como un registro `BLOQUEO-xxxx` marcado como bloqueo, de modo que ese horario deja de estar disponible. No se puede bloquear un horario que ya tenga una reserva o bloqueo.

### Catálogo de espacios
Consulta de descripción, ubicación, capacidad y estado de cada recinto: Laboratorio de Computación, Laboratorio de Ciencias, Biblioteca, Sala Sensorial, Centro de Innovación CIEMP, Sala de Reuniones / Capacitación y Huerto Escolar. Inspectoría puede cambiar el estado de cada espacio (Disponible, Ocupado, En Mantenimiento, Fuera de Servicio) y el backend registra en la auditoría el estado anterior.

### Panel de Inspectoría
- Listado de todas las solicitudes, mostrando quién generó cada una (por ejemplo: `RES-8156 - Inspector General`).
- Cambio de estado de reservas con confirmación.
- Bloqueo de espacios.
- Gestión de usuarios institucionales: creación y eliminación. El backend valida el dominio del correo, impide correos repetidos, no permite que un inspector se elimine a sí mismo y exige que siempre quede al menos un usuario de Inspectoría.
- **Historial de auditoría** cronológico. El backend registra inicios de sesión, reservas creadas, cambios de estado, usuarios creados o eliminados, cambios de estado de espacios y bloqueos; la app solo agrega el **cierre de sesión** y la **evidencia fotográfica**.

### Notificaciones
Notificaciones dentro de la app: Inspectoría recibe aviso de cada nueva solicitud y el solicitante recibe aviso cuando su reserva es aprobada, rechazada o cancelada, incluyendo el motivo si corresponde.

> **Nota:** las notificaciones se generan y se guardan en la sesión de la app (el backend no las maneja), por lo que no se conservan al cerrar la aplicación ni se envían entre dispositivos.

---

## Funciones nativas del dispositivo

### Cámara: evidencia del estado del espacio
Permite tomar una fotografía para dejar constancia de **cómo se encuentra el espacio antes y después de entregarlo**. La app solicita el permiso de cámara en tiempo de ejecución y maneja los casos en que el permiso es denegado o el dispositivo no tiene una app de cámara. La captura queda registrada como evento en el historial de auditoría (la imagen no se sube al servidor).

### Calendario: importar la reserva
Las reservas aprobadas pueden **agregarse al calendario del dispositivo** con un solo botón. La app abre el calendario nativo con el evento ya completado (espacio, actividad, motivo, fecha y horario).

---

## Tecnologías y herramientas

**App Android**
- Kotlin 2.2, Jetpack Compose y Material 3
- Navigation Compose
- Arquitectura MVVM con `ViewModel`, `StateFlow` y un repositorio como único punto de acceso a datos
- Room 2.6 (caché local, con KSP)
- Retrofit 2.11 y Gson para consumir la API REST
- API nativas de Android: cámara (`TakePicturePreview`), permisos en tiempo de ejecución y `CalendarContract`
- `minSdk` 26 y `targetSdk` 34

**Backend**
- Java 21 y Spring Boot 4 (Spring Web MVC, Spring Data JPA, Bean Validation)
- BCrypt (`spring-security-crypto`) para el hash de contraseñas
- PostgreSQL en **Neon**
- Empaquetado con Docker (`Dockerfile`) y despliegue en **Render**

**Herramientas de desarrollo**
- **Android Studio**: desarrollo de la app Android
- **Visual Studio Code**: desarrollo y edición del backend
- **Spring Boot**: framework del backend
- **Neon**: base de datos PostgreSQL en la nube
- **Render**: hosting del backend
- **Git y GitHub**: control de versiones

---

## Estructura del proyecto

**App Android**

```
com.example.mpaz_tickets
├── data      → Entidades Room, DAOs, base de datos y ReservasRepository
├── model     → Modelos de dominio y ReservaViewModel
├── network   → Retrofit: ApiService, RetrofitClient y DTOs de la API
└── ui        → Pantallas en Compose (login, inicio, crear solicitud, mis reservas,
                catálogo, panel de Inspectoría, bloqueo de espacios, historial)
```

**Backend (`reservasapi`)**

```
config/      Reloj con zona horaria, BCrypt y datos iniciales
domain/      Entidades JPA y enums (Usuario, Espacio, Reserva, Auditoria)
repository/  Interfaces Spring Data JPA
dto/         Cuerpos de petición y respuesta con validación
service/     Reglas de negocio (capacidad, 24 h, choques, transiciones, permisos)
web/         Controladores REST y manejo de errores
```

---

## API REST

URL de producción usada por la app: `https://mpaz-backend-z8hd.onrender.com/`

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/auth/login` | Inicia sesión |
| GET / POST | `/api/usuarios` | Lista / crea usuarios (crear: solo Inspectoría) |
| DELETE | `/api/usuarios/{id}?actorId=` | Elimina un usuario (solo Inspectoría) |
| GET | `/api/espacios` | Lista los espacios con su estado |
| PATCH | `/api/espacios/{tipo}/estado` | Cambia el estado de un espacio (solo Inspectoría) |
| GET | `/api/reservas?solicitanteId=` | Lista reservas (todas o de un solicitante) |
| POST | `/api/reservas` | Crea una reserva (valida capacidad, 24 h y choques de horario) |
| PATCH | `/api/reservas/{id}/estado` | Cambia el estado según las transiciones permitidas |
| POST | `/api/reservas/bloqueos` | Bloquea un espacio (solo Inspectoría) |
| GET / POST | `/api/auditoria` | Historial / registro de eventos de la app (Logout, Evidencia) |

Los errores devuelven `{"mensaje": "..."}` con el código HTTP correspondiente (400, 401, 403, 404, 409). Las instrucciones para ejecutar el backend en local (variables de entorno `NEON_URL`, `NEON_USER` y `NEON_PASSWORD`) están en el repositorio [MPAZ-backend](https://github.com/Andres779/MPAZ-backend).

---

## Requisitos y ejecución

1. Clonar el repositorio y abrirlo con Android Studio.
2. Verificar que exista el archivo `local.properties` con la ruta del SDK (Android Studio lo genera al abrir el proyecto).
3. Sincronizar Gradle y ejecutar la app. **Se necesita conexión a internet** para iniciar sesión y sincronizar los datos.
4. Para probar la cámara y el calendario, usar un emulador con imagen **Google APIs** o **Play Store**, o un dispositivo físico.
5. Para usar un backend local, levantarlo según su README y cambiar `BASE_URL` en `network/RetrofitClient.kt` (desde el emulador, el equipo anfitrión es `http://10.0.2.2:8080/`).

> Si el servidor estaba inactivo, la primera acción (por ejemplo, el inicio de sesión) puede demorar hasta un minuto. Es normal.

### Usuarios de prueba

| Correo | Contraseña | Rol |
|---|---|---|
| inspector@colegiomariapaz.cl | 123456 | Inspectoría |
| juan@colegiomariapaz.cl | 123456 | Personal Autorizado |
| ana@colegiomariapaz.cl | 123456 | Personal Autorizado |

### Flujo de prueba sugerido
1. Entrar como personal autorizado y crear una reserva para mañana o una fecha posterior.
2. Entrar como Inspectoría y aprobar la reserva desde el panel.
3. Volver al usuario solicitante: en **Reservas** aparecerán las opciones **Agendar** (calendario) y **Cámara** (evidencia).
4. Como Inspectoría, revisar el **Historial** y probar **Bloquear espacio** desde el panel.
