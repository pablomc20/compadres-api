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
│   └── security/                # SecurityConfig, JwtService, JwtAuthenticationFilter, UserPrincipal
├── auth/                        # Módulo de Autenticación y Registro JWT
│   ├── controller/              # AuthController (/auth/login, /auth/register)
│   ├── service/                 # AuthService (login + registro + activación de pre-registrados)
│   ├── repository/              # AuthUserRepository (JdbcClient)
│   └── dto/                     # LoginRequest, RegisterRequest, AuthResponse (Java Records)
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
├── projects/                    # (Próximo) Proyectos, estados e historial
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
