# Documentación de Arquitectura y Migración — Compadres API

## 1. Decisiones Arquitectónicas Clave

### 1.1. De *Package-by-Layer* a *Package-by-Feature*
En `gestor-api`, agregar una funcionalidad requería tocar hasta 8 paquetes distintos (`controller`, `business`, `service`, `repository`, `dto`, `dto/usecase`, `mapper`, `model/postgre`) y crear 4 clases casi idénticas (`*Record`, `*Result`, `*Rq`, `*Rs`).

En **`compadres-api`**, cada dominio (`auth`, `catalog`, `projects`, `contracts`, `payments`, `users`, `media`, `locations`) es un **módulo de Spring Modulith** que agrupa su propio `controller`, `service`, `repository` y `dto`:
* Si necesitas modificar cómo funciona `auth`, **todo está dentro de `com.compadres.auth`**.
* **Fronteras verificadas con `Spring Modulith`**: Los subpaquetes internos (`repository`, `controller`, `service`, `dto`) son privados a cada módulo; `shared` está declarado como `@ApplicationModule(type = Type.OPEN)` y `./mvnw test -Dtest=ModularityTests` verifica que no existan ciclos ni accesos ilegales entre módulos y genera los diagramas C4/PlantUML en `target/spring-modulith-docs`.
* Se utilizan **Java Records** directamente desde el `Repository` (`JdbcClient`) hasta el `Service`/`Controller` cuando los datos son una proyección de lectura, eliminando mapeos redundantes.

### 1.2. De Stored Procedures (`fn_*`) a `JdbcClient` + `@Transactional`
Las funciones PL/pgSQL anteriores atrapaban errores con `EXCEPTION WHEN OTHERS` y retornaban objetos JSON (`{"status": "error"}`), lo que impedía que Spring manejara el rollback automático de las transacciones y obligaba a serializar/deserializar JSON en cada consulta.
Ahora:
* **`JdbcClient`** ejecuta SQL limpio con parámetros nombrados (`:email`, `:userId`) y mapea directo a `record`s de Java.
* **`@Transactional`** en los servicios garantiza atomicidad real en operaciones compuestas (por ejemplo, insertar en `users` + `user_details`, o crear un proyecto junto con sus materiales, colores, chapes, contrato y pagos).

### 1.3. Corrección de Autenticación por Email y Teléfono (`UserPrincipal` + `JwtService`)
En `auth-api` existía una discrepancia:
* `JwtUtil.generateToken()` usaba el **teléfono** como `subject` si estaba presente (`phone != null ? phone : email`).
* `User.getUsername()` devolvía el **email** si estaba presente (`email != null ? email : phone`).
* Cuando un usuario tenía **ambos** datos (email y teléfono), `validateToken()` comparaba el `subject` del token (teléfono) contra `userDetails.getUsername()` (email), fallando la validación en peticiones subsecuentes.

En **`compadres-api`**, [`UserPrincipal`](../src/main/java/com/compadres/shared/security/UserPrincipal.java) y [`JwtService`](../src/main/java/com/compadres/shared/security/JwtService.java) están sincronizados y validan tanto por identificador principal como por `email`, `phone` o `userId`.

### 1.4. Registro de clientes: qué puede hacer cada quien

`POST /auth/register` era público y además devolvía un token JWT, por lo que cualquiera podía
crear cuentas ajenas (incluso con el correo de otra persona) y autenticarse con ellas.
El modelo actual separa las tres operaciones:

| Endpoint | Acceso | Efecto |
| :--- | :--- | :--- |
| `POST /auth/login` | Público | Devuelve token **solo si la cuenta está activa** (`users.enabled = true`). |
| `POST /auth/signup` | Público | Auto-registro de clientes. La cuenta queda **pendiente** (`enabled = false`) y **no se devuelve token**. Si el correo/teléfono ya estaba pre-registrado, se reutiliza ese mismo `user_id` para no perder la asociación con los proyectos. |
| `POST /auth/register` | **Rol `EMPLOYEE`** | Alta o activación de un cliente. La cuenta queda **activa** y se devuelve su token. Si el cliente estaba pre-registrado, se reactiva conservando su `user_id` (y por lo tanto sus proyectos) y **sin pisarle la contraseña** que ya se haya establecido. |

La defensa es doble: regla por URL en `SecurityConfig` (`hasRole("EMPLOYEE")`) y
`@PreAuthorize("hasRole('EMPLOYEE')")` en `AuthService.register`. Los 401/403 se responden en
formato **ProblemDetail (RFC 9457)** mediante `RestAuthenticationEntryPoint` y
`RestAccessDeniedHandler`.

Sobre las cuentas conviven dos banderas distintas en `users`:

* `enabled`: la cuenta está **activa** y puede iniciar sesión.
* `email_verified` / `phone_verified`: el canal fue **confirmado**. Es la base para el envío de
  OTP y para decidir a quién se le notifica (hoy todavía en `false` en todos los casos).

### 1.5. Gestión de clientes (`/users`): qué puede hacer cada quien

El módulo `users` es la consola de gestión de clientes del personal. Antes de este cambio
cualquier usuario autenticado (incluso un `CLIENT`) podía:

* dar de alta clientes con el correo o teléfono de terceros (`POST /users`), lo que además de
  generar basura permite **reservar** el correo de otra persona;
* **cambiar la contraseña** de cualquier cuenta pendiente (`PATCH /users/{id}`), de modo que al
  activarla la cuenta quedaba bajo control de quien hizo el parche;
* dar de baja cuentas ajenas (`DELETE /users/{id}`) o listar todos los clientes.

Ahora la regla es:

| Operación | Acceso |
| :--- | :--- |
| `GET /users/clients` (listado de clientes) | Solo `EMPLOYEE` |
| `POST /users` (alta pre-registrada) | Solo `EMPLOYEE` |
| `PATCH /users/{id}` (edición, incluye contraseña) | Solo `EMPLOYEE` |
| `DELETE /users/{id}` (baja lógica) | Solo `EMPLOYEE` |
| `GET /users/{id}` (ficha del usuario) | `EMPLOYEE` o el propio titular |
| `/users/{id}/addresses/**` (direcciones) | `EMPLOYEE` o el propio titular |

La separación entre "personal" y "titular" la aplica `UserAccessGuard`, que compara el
`user_id` del `UserPrincipal` con el recurso solicitado y lanza `ForbiddenException` (403) cuando
no corresponde. Los 403 se responden en formato **ProblemDetail (RFC 9457)**.

### 1.6. Proyectos (`/projects`): qué puede hacer cada quien

El módulo `projects` es el corazón del negocio y antes de este cambio cualquiera con un token
válido (incluso un `CLIENT`) podía:

* **crear proyectos** (`POST /projects`) asignando el cliente y el empleado que quisiera;
* **avanzar la máquina de estados** (`POST /projects/status`) y, de paso, adjuntar imágenes al
  proyecto y generar notificaciones;
* **leer el detalle de cualquier proyecto** (`GET /projects/{id}/details`), que incluye contrato
  (con su archivo), **pagos**, historial de estados y **datos personales** del cliente y del
  empleado (correo, teléfono y representante legal);
* **listar los proyectos de otro cliente o de otro empleado** (`GET /projectusers/client`,
  `GET /projectusers/employee`) y **la cartera de clientes de cualquier empleado**
  (`GET /projects/{employeeId}/details-client`);
* **ver las imágenes `PRIVATE`** de cualquier proyecto (`GET /projects/images/{id}`);
* y lo más grave: **`GET /public/project/{id}`**, un endpoint **sin token**, devolvía el detalle
  completo del proyecto (contrato, pagos y datos de los usuarios) a cualquiera en internet.

Ahora la regla es:

| Operación | Acceso |
| :--- | :--- |
| `POST /projects` (alta de proyecto) | Solo `EMPLOYEE` |
| `POST /projects/status` (máquina de estados) | Solo `EMPLOYEE` |
| `POST /projects/images/create` (adjuntar imagen) | Solo `EMPLOYEE` |
| `GET /projects/{employeeId}/details-client` (cartera del empleado) | Solo `EMPLOYEE` |
| `GET /projects/{projectId}/details` (detalle completo) | `EMPLOYEE` o participante del proyecto |
| `GET /projects/status/{projectId}` | `EMPLOYEE` o participante del proyecto |
| `GET /projects/images/{projectId}` y `POST /projects/images` | `EMPLOYEE` o participante del proyecto |
| `GET /projectusers/client` / `GET /projectusers/employee` | `EMPLOYEE` o el propio titular |
| `GET /public/projectlist` y `GET /public/project/{id}` | Público, **sin datos sensibles** |

Dos detalles del modelo de datos:

* La propiedad se valida en `ProjectService.requireProjectAccess`, que consulta
  `projects.user_client` y `projects.user_employee` (`ProjectRepository.findProjectOwner`) y
  acepta al personal o a cualquiera de los dos participantes del proyecto.
* La visibilidad de las imágenes se respeta: `PRIVATE` es **exclusiva del personal**, el cliente
  ve `CLIENT` y `PUBLIC`, y el catálogo público solo muestra las `PUBLIC`. Al adjuntar una
  imagen sin visibilidad explícita, esta queda `PRIVATE` (valor por defecto de
  `ImageVisibility.fromValue`).

`GET /public/project/{id}` pasó a devolver `PublicProjectResponse` (los mismos datos que el
listado público: título, estilo, medidas, categoría, estado, materiales y galería pública), **sin
contrato, sin pagos y sin datos de los usuarios**. El detalle completo sigue disponible en
`GET /projects/{id}/details`, que ya exige token y la participación en el proyecto.

> **Cambio de contrato para el frontend:** `GET /public/project/{id}` ya no devuelve
> `ProjectDetailsResponse`. Hay que actualizar las colecciones de Bruno y el front para consumir
> el DTO público; el detalle con contrato y pagos se pide a `GET /projects/{projectId}/details`.

---

## 2. Estado de Módulos Migrados

| Módulo | Origen | Estado | Descripción |
| :--- | :--- | :--- | :--- |
| **Base de Datos (`Flyway`)** | `gestor-bd/schema.sql` y `data.sql` | ✅ Completado | `V1__init_schema.sql`, `V2__seed_catalogs.sql` y `V3__seed_colors.sql` listos. |
| **Infraestructura (`shared`)** | `auth-api` / `gestor-api` | ✅ Completado | `SecurityConfig` (Security 7), `JwtService` (JJWT 0.12.6), `GlobalExceptionHandler` (`ProblemDetail`). |
| **Autenticación (`auth`)** | `auth-api` | ✅ Completado | `POST /auth/login` (público), `POST /auth/signup` (auto-registro público de clientes, sin token) y `POST /auth/register` (alta/activación de clientes, **exclusiva del personal con rol `EMPLOYEE`**). |
| **Catálogos (`catalog`)** | `gestor-api` | ✅ Completado | CRUD + Caché de Categorías (`/categories`), Materiales (`/materials`), Herrajes (`/chapes`), Colores (`/colors`) y Tags (`/tags`). |
| **Usuarios y Direcciones (`users`)** | `gestor-api` + `fn_get_address` | ✅ Completado | Alta/edición/baja de clientes (`/users`) y CRUD de direcciones (`/users/{id}/addresses`) con dirección formateada. |
| **Imágenes (`media`)** | `gestor-api` | ✅ Completado | Subida multipart, optimización de variantes (mediana y miniatura) con Thumbnailator, persistencia en MinIO y metadatos con `JdbcClient`. |
| **Proyectos (`projects`)** | `gestor-api` + `gestor-bd/functions` | ✅ Completado | Creación con materiales, colores, chapes, imágenes, contratos y pagos; máquina de estados, historial, reemplazo de `fn_read_client_projects` y catálogo público. |
| **Contratos (`contracts`)** | `gestor-api` | ✅ Completado | CRUD de contratos vinculados a proyectos, cálculo de pagos completados y firmado electrónico con `JdbcClient`. |
| **Pagos (`payments`)** | `gestor-api` | ✅ Completado | Registro de pagos por proyecto o contrato (`FIRST`, `SECOND`, `FINAL`), consulta y actualización a pagado (`/pay`). |
| **Ubicaciones Dipomex (`locations`)** | `gestor-api` | ⏹ Descartado | Descartado por requerimiento (no requerido en el alcance del proyecto). |

---

## 3. Estado Final de la Migración
La migración de `gestor-api`, `auth-api` y `gestor-bd` hacia **`compadres-api`** ha finalizado exitosamente con:
* **Java 25 LTS** con Virtual Threads habilitados (`spring.threads.virtual.enabled=true`).
* **Spring Boot 4.1.1** y arquitectura modular verificada con **Spring Modulith 2.1**.
* **Zero Stored Procedures**: Toda la lógica de negocio migrada a consultas fluidas y directas con **`JdbcClient`** y transacciones cortas (`@Transactional`).
* **Despliegue y Secretos**: Containerización multi-etapa en capa con `Dockerfile`, orquestación con `compose.yaml` y gestión de configuración sin archivos `.env` mediante **Doppler**.
* **Pruebas y Documentación de APIs**: Colecciones completas de peticiones HTTP en **Bruno** organizadas en `C:\Users\tazaz\Documents\APIS_TEST\compadres-api\`.

