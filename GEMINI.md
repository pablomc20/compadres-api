# Proyecto Compadres API (Spring Boot 4.1 + Java 25 LTS)

## Descripción General
**Compadres API** es la evolución unificada y modernizada de `gestor-api` y `auth-api`, construida desde cero sobre **Spring Boot 4.1.1** y **Java 25 LTS**. Gestiona proyectos de carpintería, catálogos (categorías, materiales, herrajes/chapes, colores, tags), contratos, pagos, galería de imágenes (MinIO), ubicaciones (Dipomex) y autenticación/autorización con JWT.

## Stack Tecnológico
- **Lenguaje:** Java 25 LTS (con Virtual Threads activados: `spring.threads.virtual.enabled=true`)
- **Framework Principal:** Spring Boot 4.1.1 (Spring Framework 7 / Jakarta EE 11)
- **Arquitectura Modular:** **Spring Modulith 2.1** (`ApplicationModules.verify()` + `Documenter` C4/PlantUML)
- **Persistencia:** PostgreSQL + **`JdbcClient`** (Spring JDBC fluido, sin sobrecarga de entidades JPA ni funciones almacenadas en BD)
- **Versionado de Base de Datos:** **Flyway** (`src/main/resources/db/migration/`)
- **Seguridad:** Spring Security 7 con Lambda DSL + **JJWT 0.12.6**
- **Manejo de Errores:** Estándar **RFC 9457 (`ProblemDetail`)** con propiedades compatibles (`error`, `description`, `status`)
- **Clientes HTTP Externos:** `@HttpExchange` + `@ImportHttpServices` (`RestClient` nativo de Spring Boot 4)

## Arquitectura por Módulos (Package-by-Feature / Vertical Slices)
Para evitar la duplicación de archivos (`*Record`, `*Result`, `*Rq`, `*Rs`) entre capas globales, el proyecto organiza su código por **dominio funcional** dentro de `com.compadres`:

```text
com.compadres
├── CompadresApiApplication.java
├── shared/                      # Infraestructura transversal
│   ├── exception/               # ProblemDetail GlobalExceptionHandler y excepciones base
│   └── security/                # SecurityConfig, JwtService, JwtAuthenticationFilter, UserPrincipal, UserAccessGuard
├── auth/                        # Módulo de Autenticación y Registro JWT
│   ├── controller/              # AuthController (/auth/login, /auth/signup, /auth/register)
│   ├── service/                 # AuthService (login + registro + auto-registro + activación de pre-registrados)
│   ├── repository/              # AuthUserRepository (JdbcClient)
│   └── dto/                     # LoginRequest, RegisterRequest, AuthResponse, SignupResponse (Java Records)
├── catalog/                     # Módulo de Catálogos (categorías, materiales, chapes, colores y tags)
│   ├── controller/              # CategoryController, MaterialController, ChapeController, ColorController, TagController
│   ├── service/                 # CatalogService (@Cacheable/@CacheEvict + generación de slugs)
│   ├── repository/              # CatalogRepository (JdbcClient)
│   └── dto/                     # CatalogItemRequest, CategoryResponse, MaterialResponse, ChapeResponse, ColorResponse, TagResponse
├── users/                       # Módulo de Usuarios, Clientes y Direcciones (reemplazo de fn_get_address)
│   ├── controller/              # UserController (/users y /users/{id}/addresses)
│   ├── service/                 # UserService (alta pre-registrada, patch, baja lógica y direcciones)
│   ├── repository/              # UserRepository (JdbcClient)
│   └── dto/                     # CreateUserRequest, PatchUserRequest, UserDetailsResponse, AddressRequest, AddressResponse
├── projects/                    # Módulo de Proyectos, estados, historial e imágenes del proyecto
│   ├── controller/              # ProjectController, ProjectUserController, ProjectImageController, PublicProjectController
│   ├── service/                 # ProjectService (alta, estados, detalle, imágenes y control de acceso por proyecto)
│   ├── repository/              # ProjectRepository, ProjectStatusRepository, ProjectUserRepository (JdbcClient)
│   └── dto/                     # CreateProjectRequest, ProjectDetailsResponse, PublicProjectResponse, ProjectUserResponse
├── contracts/                   # (Próximo) Contratos de proyectos
├── payments/                    # (Próximo) Pagos
├── media/                       # (Próximo) Imágenes con MinIO y Thumbnailator
└── locations/                   # (Próximo) Consulta de códigos postales con Dipomex (@HttpExchange)
```

## Reglas de Diseño del Proyecto
1. **Un solo DTO (`record`) por contrato de entrada/salida**: No duplicar objetos entre controlador, servicio y repositorio a menos que el modelo cambie sustancialmente.
2. **Cero lógica de negocio en Stored Procedures (`fn_*`)**: Todas las consultas SQL viven en los repositorios de cada módulo usando `JdbcClient` y son respaldadas por `@Transactional` en la capa `service`.
3. **Migraciones controladas por Flyway**: Cualquier cambio al esquema de PostgreSQL se agrega como una nueva versión (`V3__...sql`) en `src/main/resources/db/migration/`.
4. **Transacciones cortas**: Nunca realizar llamadas a servicios externos (MinIO, Dipomex) dentro de un método anotado con `@Transactional`.
5. **El registro de clientes exige token del personal**: `POST /auth/register` solo lo puede invocar un `EMPLOYEE` (regla por URL en `SecurityConfig` + `@PreAuthorize` en `AuthService`). El auto-registro público vive en `POST /auth/signup`, crea la cuenta **pendiente** (`users.enabled = false`) y **no devuelve token**: la activación la hace el personal o, en el futuro, la verificación por OTP (`users.email_verified`).
6. **La gestión de clientes es del personal**: en `/users`, el listado, el alta, el parche y la baja exigen rol `EMPLOYEE` (regla por URL + `@PreAuthorize`); la ficha de un usuario y sus direcciones solo las ve el personal o el propio titular, según `UserAccessGuard`.
7. **Los proyectos solo los gestiona el personal**: `POST /projects`, `POST /projects/status`, `POST /projects/images/create` y `GET /projects/{employeeId}/details-client` exigen rol `EMPLOYEE` (regla por URL + `@PreAuthorize`). El detalle, el estado y las imágenes de un proyecto (`GET /projects/{id}/details`, `GET /projects/status/{id}`, `GET /projects/images/{id}`, `GET /projectusers/**`) los ve el personal o quien participa en él (cliente o empleado asignado); la propiedad se valida en `ProjectService.requireProjectAccess`. Las imágenes `PRIVATE` son exclusivas del personal.
8. **El catálogo público no expone datos sensibles**: `GET /public/project/{id}` devuelve solo `PublicProjectResponse` (datos de catálogo y galería pública), **sin contrato, pagos ni datos de los usuarios**; el detalle completo vive en el endpoint autenticado `GET /projects/{id}/details`.
