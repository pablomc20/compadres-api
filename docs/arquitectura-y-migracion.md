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

---

## 2. Estado de Módulos Migrados

| Módulo | Origen | Estado | Descripción |
| :--- | :--- | :--- | :--- |
| **Base de Datos (`Flyway`)** | `gestor-bd/schema.sql` y `data.sql` | ✅ Completado | `V1__init_schema.sql`, `V2__seed_catalogs.sql` y `V3__seed_colors.sql` listos. |
| **Infraestructura (`shared`)** | `auth-api` / `gestor-api` | ✅ Completado | `SecurityConfig` (Security 7), `JwtService` (JJWT 0.12.6), `GlobalExceptionHandler` (`ProblemDetail`). |
| **Autenticación (`auth`)** | `auth-api` | ✅ Completado | `POST /auth/login` y `POST /auth/register` (incluyendo activación de cuentas pre-registradas por teléfono/correo). |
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

