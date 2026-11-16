## 3. Arquitectura de la Información y Secciones del Sitio 🏗️

Esta sección define la experiencia que debe construir el frontend y sus límites con respecto al contrato actual de `compadres-api`. Las rutas protegidas requieren `Authorization: Bearer <token>` y las respuestas deben tratarse como la fuente de verdad para nombres de campos, roles y estados.

### 3.1 Página de Inicio (Home — Pública)

1. **Hero de bienvenida:** mensaje principal acompañado de fotografías de alta resolución del taller o de proyectos terminados.
   - CTA principal: **`NUESTROS PROYECTOS`**, que lleva a `/galeria`.
   - CTA secundario recomendado: **`COTIZAR PROYECTO`**, que lleva al flujo de contacto definido por el frontend.
2. **Introducción y filosofía:** bloque editorial sobre la pasión por la madera, el trabajo artesanal, la selección de maderas finas (Parota, Nogal, Encino y Cedro) y la atención al detalle.
3. **Proyectos destacados:** consumir `GET /public/projectlist?page=0&size=4`. Solo deben mostrarse proyectos que el personal haya publicado y cuyo estado sea `DELIVERED`; pueden tener la galería vacía.
4. **Testimonios:** sección editorial de prueba social. No existe actualmente un endpoint de testimonios en el backend.

### 3.2 Galería de Proyectos / Portafolio Público (`/galeria`)

* **Consumo base:**
  - `GET /public/projectlist?page={page}&size={size}`.
  - `GET /categories/all`.
  - `GET /tags/all`.
* **Criterio de publicación:** el backend solo devuelve proyectos con `status = DELIVERED` y `visibleInPortfolio = true`. La existencia de imágenes no es requisito; una galería vacía es válida.
* **Filtros y agrupaciones visuales:** las categorías semilla actuales incluyen Mesas, Sillas, Escritorios, Closets, Camas, Burós, Cómodas, Libreros, Repisas, Muebles de TV, Alacenas, Barras, Recepciones, Mostradores, Puertas y Cocinas Integrales. La interfaz puede agruparlas como:
  - **Muebles residenciales:** Mesas, Sillas, Escritorios, Closets, Camas, Burós, Cómodas, Libreros, Repisas, Muebles de TV, Alacenas y Cocinas Integrales.
  - **Estructuras y carpintería arquitectónica:** Puertas y Barras.
  - **Comercial y proyectos mixtos:** Recepciones y Mostradores; los estilos como Industrial o Moderno provienen de tags o del campo `style`.
* **Limitación actual de filtros:** `/public/projectlist` solo acepta `page` y `size`; no existe filtrado server-side por categoría o tag. Si el frontend requiere filtros sobre todo el catálogo, deberá solicitarse una ampliación del endpoint. No se debe presentar como una capacidad actual del backend.

#### Vista de detalle público (`/galeria/:id`)

* Consume `GET /public/project/{id}` y recibe `PublicProjectResponse`.
* Muestra `title`, `style`, `size`, `category`, `materials`, `colors`, `chapes`, `additionals`, `startDate`, `endDate`, `realEndDate` y `gallery`.
* Cada elemento de `gallery` ya contiene `filePath`, `medPath` y `thumbPath`; deben utilizarse directamente como `src`. No se debe anteponer nuevamente `/images/file/`.
* Un proyecto no publicado o que no esté en `DELIVERED` no debe abrirse como detalle público; el backend responde como recurso no encontrado.
* **Privacidad por diseño:** la vista no expone contratos, presupuestos, pagos, usuarios ni datos personales del cliente.

### 3.3 Autenticación, Registro y Recuperación de Contraseña (`/login`, `/signup`, `/forgot-password`)

#### Inicio de sesión (`/login`)

* Consume `POST /auth/login` con:

  ```json
  { "username": "correo@ejemplo.com o teléfono", "password": "..." }
  ```

* `username` acepta correo electrónico o teléfono.
* La respuesta `AuthResponse` incluye `token` cuando corresponde, `role`, `active`, `emailVerified`, `id`, `name`, `email`, `phone` y `uriImage`.
* Redirección por rol:
  - `CLIENT` → `/mi-proyecto`.
  - `EMPLOYEE` o `ADMIN` → `/admin`.
  - La sección de catálogos solo debe habilitarse para `ADMIN`.

#### Auto-registro de clientes (`/signup`)

* Consume `POST /auth/signup` con `name`, `email` o `phone`, `password` y `projectId`.
* El backend exige un usuario previamente registrado por el personal y valida que `projectId` pertenezca a ese cliente.
* Si es válido, completa la cuenta, la deja habilitada para iniciar sesión y **no devuelve un JWT**. El frontend debe redirigir a `/login`.
* Si falta el proyecto, no existe el pre-registro o el proyecto no pertenece al cliente, se muestra el `ProblemDetail` de validación.

#### Recuperación de contraseña por OTP (`/forgot-password`)

1. El usuario envía `POST /auth/forgot-password` con `{ "username": "correo o teléfono" }`.
2. Para una cuenta activa, el backend invalida códigos anteriores, genera un OTP numérico de 6 dígitos y lo envía al correo asociado, con vigencia de 15 minutos.
3. La respuesta HTTP **no contiene el código**; solo informa que se envió de forma uniforme para evitar enumeración de cuentas.
4. El usuario envía `POST /auth/reset-password` con `username`, `code` y `newPassword` de al menos 8 caracteres. El código se bloquea al alcanzar 3 intentos fallidos.
5. Al completar el proceso, el frontend redirige a `/login`.

> Si el usuario solicita recuperación usando teléfono, debe existir un correo asociado para que el backend pueda entregar el código por email.

#### Activación y verificación de correo (`/auth/otp/send`, `/auth/otp/verify`)

1. `POST /auth/otp/send` envía un código de 6 dígitos con vigencia de 15 minutos y cooldown de 60 segundos. Puede ser público con `{ "email": "..." }` o autenticado sin cuerpo, tomando el correo de la sesión.
2. `POST /auth/otp/verify` recibe `code` y, para solicitudes públicas, `email`; una sesión autenticada puede resolver el correo desde el JWT.
3. Al validar el código, la respuesta devuelve `emailVerified: true`; la cuenta queda habilitada y el correo verificado.

### 3.4 Portal del Cliente: Seguimiento de Pedido (`/mi-proyecto` y `/mi-proyecto/:projectId`)

#### Mis proyectos

* Consume `GET /projectusers/client?clientId={userId}&type={IN_COURSE|NEW|FINISHED}` usando el `id` del usuario autenticado.
* Cada elemento puede mostrar `title`, `startDate`, `estimatedCompletionDate`, `actualCompletionDate`, `daysRemaining`, `status` y `lastStatusDate`.
* El cliente solo puede consultar sus propios proyectos; el backend valida la pertenencia.

#### Estado de verificación de correo y notificaciones

* Si `emailVerified === false`, la interfaz debe mostrar el canal de email como no disponible y ofrecer **Verificar correo**.
* Mensaje recomendado:

  > ✉️ *Verifica tu correo electrónico para recibir notificaciones y fotos de avance directo en tu bandeja de entrada.*

* El modal solicita y valida el OTP mediante `/auth/otp/send` y `/auth/otp/verify`.
* El backend genera notificaciones in-app al cambiar el estado. Envía email únicamente cuando el proyecto avanza a `FINISHED` o `DELIVERED`, existe al menos una fotografía de evidencia y el correo del cliente está verificado.
* Actualmente no existe un endpoint de preferencias para activar o desactivar un switch de notificaciones; el frontend no debe simular una preferencia persistente que el backend no almacena.

#### Detalle del pedido (`GET /projects/{projectId}/details`)

* **Especificaciones técnicas (`project`):** título, estilo, dimensiones, categoría, materiales, colores, herrajes y fechas (`startDate`, `endDate`, `realEndDate`).
* **Línea de avance (`project.status` + `statusHistory`):** renderiza los estados reales y la fecha/hora `dateChanged`. El historial llega del más reciente al más antiguo; para una línea cronológica debe invertirse en la interfaz.

**Regla de presentación del estado final:** el frontend debe combinar `project.status` con `project.realEndDate`; el valor de `status` por sí solo no distingue entre un proyecto listo para entrega y uno ya entregado.

| Condición del API | Texto que debe mostrar la UI | Línea de progreso |
| :--- | :--- | :--- |
| `status === "FINISHED"` | **El proyecto ha sido ensamblado** | Visible |
| `status === "DELIVERED" && realEndDate === null` | **Mueble terminado / listo para entrega** | Visible |
| `status === "DELIVERED" && realEndDate !== null` | **Mueble entregado** | Oculta |

Esta es una regla de presentación para el frontend. No deben modelarse dos estados distintos llamados `DELIVERED`: la fecha `realEndDate` es la que determina si el mueble ya fue entregado y si debe ocultarse la línea de progreso.
* **Contrato y pagos (`contract` + `payments`):**
  - contrato: `budget`, `numberPayment`, `numberPaymentPaid`, `description`, `status` y `fileUrl`;
  - pagos: `amount`, `paymentDate`, `type` (`FIRST`, `SECOND`, `FINAL`) y el indicador de pago según el DTO recibido (`isPaid` dentro de `ProjectDetailsResponse`).
* **Galería de avance:** consume `GET /projects/images/{projectId}`. El cliente recibe imágenes `CLIENT` y `PUBLIC`, nunca `PRIVATE`. Las imágenes se clasifican por `INITIAL`, `PROGRESS`, `FINAL`, `PORTAFOLIO` o `GARANTY`; la respuesta entrega `filename` y `ext`, por lo que el frontend construye `/images/file/{filename}_{thumb|med|orig}{ext}`.
* **Soporte contextual:** el botón **`CHATEAR SOBRE ESTE PROYECTO`** puede usar el teléfono del empleado en `users.phone` y el título del proyecto para generar un enlace de WhatsApp. Debe normalizar el teléfono al formato requerido por `https://wa.me/`.

### 3.5 Sección “Sobre Nosotros” y Página de Contacto (`/nosotros`, `/contacto`)

* **Sobre Nosotros:** comunicar excelencia artesanal, maderas seleccionadas, herrajes de cierre suave o telescópicos y acabados de precisión.
* **Contacto:** mostrar formulario de Nombre, Email, Teléfono, Asunto y Mensaje, datos directos y mapa de Google Maps.
* **Límite de integración:** el backend actual no expone un endpoint de contacto ni de envío de prospectos. El formulario requiere una integración adicional o debe quedar como interacción visual hasta definir ese contrato.

---

### 3.6 Panel de Administración (`/admin` — Roles `EMPLOYEE` y `ADMIN`)

Interfaz segura en **Modo Oscuro profesional** con navegación lateral y permisos diferenciados según el rol en el JWT (`EMPLOYEE` vs `ADMIN`, donde `ADMIN` posee `ROLE_ADMIN` + `ROLE_EMPLOYEE`):

1. **Dashboard del Personal (`EMPLOYEE` / `ADMIN`):**
   * Proyectos asignados por estado (`GET /projectusers/employee?employeeId={id}&type={IN_COURSE|NEW|FINISHED}`) y cartera de clientes (`GET /projects/{employeeId}/details-client`).
2. **Gestión de Clientes (`/admin/clientes` — `EMPLOYEE` / `ADMIN`):**
   * Listado (`GET /users/clients`), alta pre-registrada con datos fiscales opcionales RFC/Razón Social (`POST /users`), activación con credenciales (`POST /auth/register`), edición (`PATCH /users/{id}`), baja (`DELETE /users/{id}`) y libreta de direcciones (`GET/POST/PUT/DELETE /users/{id}/addresses`).
3. **Constructora de Proyectos (`/admin/proyectos/nuevo` — `EMPLOYEE` / `ADMIN`):**
   * Formulario integral que consume `POST /projects` para crear en una sola transacción el proyecto, asignando cliente, empleado, categoría, selección múltiple de materiales, colores y herrajes (`chapes`), imágenes iniciales, contrato y programación de pagos. Los selectores consumen `GET /{catalogo}/all` en modo lectura.
4. **Control de Máquina de Estados y Evidencia Fotográfica (`/admin/proyectos/:id` — `EMPLOYEE` / `ADMIN`):**
   * Subida multipart de imágenes (`POST /images` con campo `file` o `files`), asociación al proyecto (`POST /projects/images/create` definiendo `type`: `INITIAL | PROGRESS | FINAL | PORTAFOLIO | GARANTY` y `visibility`: `PRIVATE | CLIENT | PUBLIC`) y avance de fase (`POST /projects/status`).
5. **Gestión de Contratos y Pagos (`EMPLOYEE` / `ADMIN`):**
   * Actualización/firma de contrato (`PATCH /contracts/{contractId}`) y registro de cobros (`POST /payments`, `PATCH /payments/{id}/pay`).
6. **Administración de Catálogos (`/admin/catalogos` — Exclusivo Rol `ADMIN`):**
   * Esta sección de la barra lateral **solo se habilita para usuarios con `role === 'ADMIN'`**.
   * Permite el CRUD completo de Categorías (`/categories`), Materiales (`/materials`), Herrajes (`/chapes`), Colores (`/colors`) y Tags (`/tags`):
     * **Alta y Edición (`POST` / `PUT`):** Normaliza el nombre y autogenera el `slug` sin acentos; si el nombre o `slug` ya existe, muestra alerta a partir de `HTTP 400 DataValidationException`.
     * **Eliminación (`DELETE`):** Verifica que el elemento no esté en uso; si está asociado a uno o más proyectos, bloquea el borrado con `HTTP 400 DataValidationException`.
     * **Sincronización de Caché:** Cada mutación exitosa ejecuta `@CacheEvict(allEntries = true)` en el backend para que el portafolio público y los selectores reflejen el cambio de inmediato.

---

## 4. Especificaciones Técnicas e Integración Backend 💻

### 4.1 Infraestructura, Puertos y Despliegue

* **Dominio:** `carpinteriamarqz.online` y `www.carpinteriamarqz.online`
* **Contenedor Backend (`compadres-api`):** Expuesto en el puerto **`8080`** (`http://localhost:8080`), configurado con Java 25 Virtual Threads, PostgreSQL y almacenamiento de objetos MinIO.
* **CORS:** Configurado en `SecurityConfig` mediante la variable `ALLOWED_ORIGINS` (por defecto `http://localhost:3000,http://localhost:5173` en desarrollo).
* **Reverse Proxy (Nginx):**

```nginx
server {
    listen 80;
    server_name carpinteriamarqz.online www.carpinteriamarqz.online;

    # Frontend SPA (React / Next.js / Astro / Vite)
    location / {
        proxy_pass http://localhost:3000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    # Backend API (compadres-api en puerto 8080)
    # Nota: la barra final en proxy_pass reescribe /api/ruta -> /ruta
    location /api/ {
        client_max_body_size 25M;
        proxy_pass http://localhost:8080/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

> **Estrategia de esquema:** Flyway está deshabilitado intencionalmente en este proyecto. El despliegue aplica el esquema completo desde `src/main/resources/db/schema_base.sql`, que es la fuente de verdad de la base de datos para el entorno objetivo. Las migraciones `db/migration` no forman parte del flujo operativo actual.

---

### 4.2 Mapa Completo de Endpoints REST (`compadres-api`)

> [!NOTE]
> Todas las rutas protegidas requieren el header `Authorization: Bearer <token>`. El enum `role_type` en PostgreSQL (`V4__add_admin_role.sql`) contempla tres roles: `CLIENT`, `EMPLOYEE` y `ADMIN` (donde `ADMIN` incluye todas las autoridades de `EMPLOYEE` más `ROLE_ADMIN`).

#### A. Autenticación y Recuperación (`/auth`)

| Método | Ruta | Acceso | Cuerpo (Request) | Respuesta | Descripción |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/auth/login` | Público | `LoginRequest` | `AuthResponse` (`200`) | Inicia sesión por correo o teléfono (solo cuentas con `active = true`). |
| `POST` | `/auth/signup` | Público | `RegisterRequest` | `SignupResponse` (`201`) | Auto-registro de cliente (exige pre-registro previo + `projectId`). Activa la cuenta (`active = true`) para iniciar sesión de inmediato y **no emite token**. |
| `POST` | `/auth/register` | `EMPLOYEE` / `ADMIN` | `RegisterRequest` | `AuthResponse` (`200`) | Alta o activación inmediata de un cliente por parte del personal. |
| `POST` | `/auth/forgot-password` | Público | `ForgotPasswordRequest` | `ForgotPasswordResponse` (`200`) | Genera un código OTP de 6 dígitos (expira en 15 min) para cuentas activas. |
| `POST` | `/auth/reset-password` | Público | `ResetPasswordRequest` | `ResetPasswordResponse` (`200`) | Valida el código OTP (máx. 3 intentos) y actualiza la contraseña con BCrypt. |
| `POST` | `/auth/otp/send` | Público / Autenticado | `SendOtpRequest` (opcional si autenticado) | `SendOtpResponse` (`200`) | Envía código OTP de 6 dígitos al correo electrónico para activación y verificación. |
| `POST` | `/auth/otp/verify` | Público / Autenticado | `VerifyOtpRequest` | `VerifyOtpResponse` (`200`) | Valida el OTP, marca `email_verified = TRUE`, activa la cuenta y desbloquea notificaciones. |

#### B. Portafolio Público y Renderizado de Imágenes (`/public`, `/images/file`)

| Método | Ruta | Acceso | Parámetros | Respuesta | Descripción |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/projectlist` | Público | `?page=0&size=10` | `PublicProjectPageResponse` | Lista paginada de proyectos con estado `DELIVERED` para la galería pública. La publicación no depende de que tengan imágenes. |
| `GET` | `/public/project/{id}` | Público | `id` (UUID) | `PublicProjectResponse` | Detalle público de un proyecto `DELIVERED` con galería `PUBLIC` (sin datos sensibles). |
| `GET` | `/images/file/{filename}` | Público | `filename` (o vía `/file/{filename}`) | `byte[]` (`image/*`) | Sirve el archivo binario desde MinIO con caché (`max-age=86400`). |

#### C. Proyectos y Seguimiento (`/projects`, `/projectusers`)

| Método | Ruta | Acceso | Request / Params | Respuesta | Descripción |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/projects` | `EMPLOYEE` / `ADMIN` | `CreateProjectRequest` | `CreateProjectResponse` (`201`) | Crea un proyecto con catálogos y pagos opcionales. El contrato también es opcional: sin contrato inicia en `DELIVERED`; con contrato inicia en `NOT_APPLIED` y persiste el contrato. |
| `GET` | `/projects/{projectId}/details` | `EMPLOYEE` / `ADMIN` o Participante | `projectId` (UUID) | `ProjectDetailsResponse` | Detalle integral: proyecto, contrato, pagos, historial de estados y usuarios. |
| `GET` | `/projects/status/{projectId}` | `EMPLOYEE` / `ADMIN` o Participante | `projectId` (UUID) | `ProjectStatusResponse` | Devuelve el estatus actual (`{"status": "CUT"}`). |
| `POST` | `/projects/status` | `EMPLOYEE` / `ADMIN` | `ChangeStatusProjectRequest` | `204 No Content` | Avanza el proyecto al siguiente estado en la máquina de estados. |
| `PUT` | `/projects/{projectId}/portfolio-visibility` | `EMPLOYEE` / `ADMIN` | `{"visibleInPortfolio": true\|false}` | `ProjectPortfolioVisibilityResponse` | Habilita u oculta individualmente un proyecto en el portafolio. La publicación efectiva siempre exige estado `DELIVERED`; las imágenes son opcionales. |
| `GET` | `/projects/images/{projectId}` | `EMPLOYEE` / `ADMIN` o Participante | `?type=PROGRESS` (opc.) | `List<ProjectImageResponse>` | Lista imágenes del proyecto filtradas según el rol del usuario. |
| `POST` | `/projects/images/create` | `EMPLOYEE` / `ADMIN` | `ProjectImageRequest` | `204 No Content` | Vincula una imagen subida en `/images` a un proyecto con tipo y visibilidad. |
| `GET` | `/projectusers/client` | `EMPLOYEE` / `ADMIN` o Titular | `?clientId={uuid}&type={IN_COURSE\|NEW\|FINISHED}` | `List<ProjectUserResponse>` | Lista los proyectos de un cliente para su portal de seguimiento. |
| `GET` | `/projectusers/employee` | `EMPLOYEE` / `ADMIN` o Titular | `?employeeId={uuid}&type={IN_COURSE\|NEW\|FINISHED}` | `List<ProjectUserResponse>` | Lista los proyectos asignados a un empleado. |
| `GET` | `/projects/{employeeId}/details-client` | `EMPLOYEE` / `ADMIN` | `employeeId` (UUID) | `List<DetailsClientResponse>` | Cartera de proyectos/clientes asignados al empleado. |

**Construcción de URLs para `GET /projects/images/{projectId}`:**

La respuesta `ProjectImageResponse` devuelve `filename` y `ext`, no rutas completas. Para obtener una variante se debe usar directamente esta convención:

```text
const imageUrl = (image, variant = "thumb") =>
  `/images/file/${image.filename}_${variant}${image.ext}`;

// Variantes válidas: orig, med, thumb
imageUrl(image, "thumb"); // /images/file/image-1720000000000-a1b2c3d4_thumb.jpg
imageUrl(image, "med");   // /images/file/image-1720000000000-a1b2c3d4_med.jpg
imageUrl(image, "orig");  // /images/file/image-1720000000000-a1b2c3d4_orig.jpg
```

El prefijo se resuelve contra el host de la API, por ejemplo `https://carpinteriamarqz.online/api` si el frontend consume la API mediante el reverse proxy. No se debe usar `imageId` para construir la URL.

Los clientes nunca reciben imágenes `PRIVATE`; el backend filtra esas imágenes antes de serializar la respuesta. El personal puede recibir imágenes `PRIVATE`, `CLIENT` y `PUBLIC`. El parámetro `type` es opcional y acepta `INITIAL`, `PROGRESS`, `FINAL`, `PORTAFOLIO` y `GARANTY`.

**Evidencia requerida al avanzar de estado:**

| Estado actual | Siguiente estado | Evidencia obligatoria | Visibilidad aplicada automáticamente |
| :--- | :--- | :--- | :--- |
| `ASSEMBLED` | `FINISHED` | Al menos un `imageId` en `imagesIds`, asociado como `PROGRESS` | `CLIENT` |
| `FINISHED` | `DELIVERED` | Al menos un `imageId` en `imagesIds`, asociado como `FINAL` | `CLIENT` |

La validación ocurre cuando se intenta **salir del estado actual**, no cuando se entra al siguiente estado. Por ello, no se exige evidencia para `CUT → ASSEMBLED` ni para `ASSEMBLED → FINISHED` con tipo `FINAL`; el tipo `PROGRESS` se solicita al salir de `ASSEMBLED` y `FINAL` al salir de `FINISHED`.

> Las evidencias automáticas se guardan como `CLIENT`: el cliente participante puede verlas en `GET /projects/images/{projectId}`, pero no aparecen en el portafolio público (`PUBLIC`).

#### D. Gestión de Imágenes Multimedia (`/images`)

| Método | Ruta | Acceso | Request | Respuesta | Descripción |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/images` | `EMPLOYEE` / `ADMIN` | `multipart/form-data` (`file` o `files`) | `ImageUploadResponse` (`201`) | Sube imágenes a MinIO, genera miniaturas y devuelve `{"idImages": ["uuid"]}`. |
| `GET` | `/images` | Autenticado | — | `List<ImageResponse>` | Lista metadatos y rutas (`filePath`, `medPath`, `thumbPath`) de imágenes. |
| `GET` | `/images/{id}` | Autenticado | `id` (UUID) | `ImageResponse` | Obtiene metadatos de una imagen específica. |
| `DELETE` | `/images/{id}` | `EMPLOYEE` / `ADMIN` | `id` (UUID) | `204 No Content` | Elimina imagen de MinIO y base de datos. |

#### E. Catálogos y Caché (`/categories`, `/materials`, `/chapes`, `/colors`, `/tags`)

![Flujo de Gestión de Catálogos y Caché (Rol ADMIN)](./flujo-catalogos-admin.png)

Cada uno de los 5 catálogos expone la misma estructura REST con lectura pública en caché y escritura restringida exclusivamente a **`ADMIN`**:

| Método | Ruta | Acceso | Cuerpo (Request) | Respuesta | Reglas de Negocio y Caché |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/{catalogo}/all` | **Público** | — | `List<*Response>` (`200`) | Consulta primero `@Cacheable`; en caso de *Cache Miss*, lee de PostgreSQL (`JdbcClient`) y almacena el resultado `(id, name, slug)` en caché. |
| `POST` | `/{catalogo}` | **Exclusivo `ADMIN`** | `CatalogItemRequest` | `*Response` (`201`) | Normaliza el nombre y autogenera el `slug` sin acentos. Si el nombre o `slug` está duplicado devuelve `HTTP 400 DataValidationException`. Si es válido, persiste e invalida la caché (`@CacheEvict(allEntries = true)`). |
| `PUT` | `/{catalogo}/{id}` | **Exclusivo `ADMIN`** | `CatalogItemRequest` | `*Response` (`200`) | Normaliza nombre/slug, valida que no exista duplicado (`HTTP 400`), actualiza el registro e invalida la caché (`@CacheEvict(allEntries = true)`). |
| `DELETE` | `/{catalogo}/{id}` | **Exclusivo `ADMIN`** | — | `204 No Content` | Verifica si el elemento está asociado a algún proyecto; si lo está, bloquea con `HTTP 400 DataValidationException` (*"No se puede eliminar porque está asociado a uno o más proyectos"*). Si no, elimina e invalida la caché (`@CacheEvict(allEntries = true)`). |

> [!WARNING]
> Cualquier intento de invocación `POST`, `PUT` o `DELETE` sobre catálogos sin token o con rol `CLIENT` / `EMPLOYEE` es rechazado con **`HTTP 401 / 403 Forbidden`** (*Mutaciones exclusivas de Administrador*).

#### F. Usuarios, Clientes y Direcciones (`/users`)

| Método | Ruta | Acceso | Request | Respuesta | Descripción |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/users/clients` | `EMPLOYEE` / `ADMIN` | — | `List<UserClientResponse>` | Lista simplificada (`id`, `name`) de clientes activos/pre-registrados. |
| `POST` | `/users` | `EMPLOYEE` / `ADMIN` | `CreateUserRequest` | `UserIdResponse` (`201`) | Pre-registra un cliente con datos de contacto y fiscales. |
| `GET` | `/users/{id}` | `EMPLOYEE` / `ADMIN` o Titular | `id` | `UserDetailsResponse` | Consulta ficha detallada del usuario. |
| `PATCH` | `/users/{id}` | `EMPLOYEE` / `ADMIN` | `PatchUserRequest` | `UserIdResponse` | Actualización parcial de datos del cliente o contraseña. |
| `DELETE` | `/users/{id}` | `EMPLOYEE` / `ADMIN` | `id` | `204 No Content` | Baja lógica del usuario. |
| `GET / POST` | `/users/{id}/addresses` | `EMPLOYEE` / `ADMIN` o Titular | `AddressRequest` (en POST) | `AddressResponse` | Lista o agrega direcciones del usuario (incluye `formattedAddress`). |
| `GET / PUT / DELETE` | `/users/{id}/addresses/{addressId}` | `EMPLOYEE` / `ADMIN` o Titular | `AddressRequest` (en PUT) | `AddressResponse` / `204` | Consulta, edita o elimina una dirección específica. |

#### G. Contratos y Pagos (`/contracts`, `/payments`)

* **Contratos:**
  * `POST /contracts` (`ContractRequest`, acceso `EMPLOYEE` / `ADMIN`) → Crea contrato vinculado a proyecto.
  * `GET /contracts/{contractId}` y `GET /contracts/project/{projectId}` (Autenticado) → Devuelve `ContractResponse`.
  * `PATCH /contracts/{contractId}` (`PatchContractRequest`, acceso `EMPLOYEE` / `ADMIN`) → Actualiza monto, archivo (`fileUrl`), estado o firma (`signed: true`).
  * `DELETE /contracts/{contractId}` (acceso `EMPLOYEE` / `ADMIN`) → Elimina contrato.
* **Pagos:**
  * `POST /payments` (`CreatePaymentRequest`, acceso `EMPLOYEE` / `ADMIN`) → Registra un pago (`type`: `FIRST | SECOND | FINAL`).
  * `GET /payments/{id}`, `GET /payments/project/{projectId}`, `GET /payments/contract/{contractId}` (Autenticado) → Devuelve `PaymentResponse`.
  * `PATCH /payments/{id}/pay` (`MarkPaymentPaidRequest`, acceso `EMPLOYEE` / `ADMIN`) → Marca un pago como liquidado (`isPaid: true`, `paymentDate`).
  * `DELETE /payments/{id}` (acceso `EMPLOYEE` / `ADMIN`) → Elimina registro de pago.

**Nombre del indicador de pago:** los endpoints directos de `/payments` serializan el campo como `paid`. En cambio, el arreglo `payments` dentro de `ProjectDetailsResponse` serializa el mismo concepto como `isPaid`. El frontend debe mapear ambos nombres a una propiedad interna única, por ejemplo `isPaid`, antes de renderizar el estado del pago.

---

### 4.3 Contratos de Datos Principales (JSON Schemas / DTOs)

#### Autenticación (`LoginRequest` / `AuthResponse`)
```json
// POST /auth/login - Request
{
  "username": "cliente@correo.com",
  "password": "Password123!"
}

// POST /auth/login - Response (200 OK)
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Juan Pérez",
  "uriImage": null,
  "role": "CLIENT",
  "email": "cliente@correo.com",
  "phone": "5512345678",
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "active": true,
  "emailVerified": false
}

// POST /auth/forgot-password - Request
{
  "username": "cliente@correo.com"
}

// POST /auth/forgot-password - Response (200 OK)
{
  "message": "Si los datos coinciden con una cuenta activa, recibirás un código temporal de 6 dígitos que expira en 15 minutos.",
  "expiresInMinutes": 15
}

// El código no se devuelve en la respuesta HTTP.
// Se envía al correo asociado a la cuenta y el usuario debe introducirlo
// en la solicitud posterior de /auth/reset-password.

// POST /auth/reset-password - Request
{
  "username": "cliente@correo.com",
  "code": "482910",
  "newPassword": "NuevaPassword123!"
}

// POST /auth/reset-password - Response (200 OK)
{
  "message": "La contraseña se ha restablecido correctamente. Ya puede iniciar sesión."
}

// POST /auth/otp/send - Request (Público o Autenticado)
{
  "email": "cliente@correo.com"
}

// POST /auth/otp/send - Response (200 OK)
{
  "message": "Si los datos coinciden con una cuenta registrada, recibirás un código temporal de 6 dígitos que expira en 15 minutos.",
  "expiresInMinutes": 15
}

// POST /auth/otp/verify - Request
{
  "email": "cliente@correo.com",
  "code": "482910"
}

// POST /auth/otp/verify - Response (200 OK)
{
  "message": "Correo electrónico verificado exitosamente. Tu cuenta está activa.",
  "emailVerified": true
}
```

#### Detalle Público de Proyecto (`PublicProjectResponse` — `GET /public/project/{id}`)
```json
{
  "projectId": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
  "title": "Comedor Imperial en Parota",
  "style": "Industrial Moderno",
  "size": "240cm x 110cm x 78cm",
  "category": "Mesas",
  "status": "DELIVERED",
  "chapes": "Patas Metálicas, Niveladores",
  "colors": "Parota, Negro",
  "materials": "Madera de Parota, Acero",
  "additionals": "Acabado en poliuretano mate resistente a humedad",
  "startDate": "2026-09-01",
  "endDate": "2026-10-01",
  "realEndDate": "2026-09-29",
  "gallery": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "filePath": "/images/file/comedor-parota-full_orig.jpg",
      "medPath": "/images/file/comedor-parota-full_med.jpg",
      "thumbPath": "/images/file/comedor-parota-full_thumb.jpg",
      "size": 245120,
      "mimeType": "image/jpeg"
    }
  ],
  "statusHistory": [
    { "currentStatus": "NOT_APPLIED", "dateChanged": "2026-09-01T10:15:00" },
    { "currentStatus": "DESIGNED", "dateChanged": "2026-09-05T12:30:00" },
    { "currentStatus": "ACQUIRED", "dateChanged": "2026-09-10T09:00:00" },
    { "currentStatus": "CUT", "dateChanged": "2026-09-16T16:45:00" },
    { "currentStatus": "ASSEMBLED", "dateChanged": "2026-09-22T18:20:00" },
    { "currentStatus": "FINISHED", "dateChanged": "2026-09-27T11:00:00" },
    { "currentStatus": "DELIVERED", "dateChanged": "2026-09-29T17:30:00" }
  ]
}
```
*(Para renderizar cada imagen en un tag `<img>`, el frontend debe utilizar directamente el valor recibido en `thumbPath`, `medPath` o `filePath`. Estos campos ya contienen la ruta relativa completa bajo `/images/file/`; no se debe anteponer nuevamente ese prefijo.)*

#### Detalle Privado de Seguimiento (`ProjectDetailsResponse` — `GET /projects/{projectId}/details`)
```json
{
  "project": {
    "projectId": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "title": "Closet Vestidor en Encino",
    "style": "Minimalista",
    "size": "320cm x 240cm x 60cm",
    "category": "Closets",
    "status": "ASSEMBLED",
    "chapes": "Bisagras de Cierre Suave, Correderas Telescópicas, Iluminación LED",
    "colors": "Encino, Chocolate",
    "materials": "Madera de Encino, MDF, Triplay",
    "additionals": "Incluye isla central con cajonera oculta",
    "realEndDate": null,
    "startDate": "2026-10-01",
    "endDate": "2026-11-05"
  },
  "contract": {
    "contractId": "11bf5b37-e0b8-42e0-8dcf-dc8c4aefc000",
    "budget": 48500.00,
    "numberPayment": 2,
    "numberPaymentPaid": 1,
    "description": "Fabricación e instalación de closet vestidor a medida",
    "status": "SIGNED",
    "fileUrl": "contrato-closet-encino.pdf"
  },
  "payments": [
    {
      "paymentId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "amount": 24250.00,
      "type": "FIRST",
      "paymentDate": "2026-10-01",
      "isPaid": true
    },
    {
      "paymentId": "2c5ea4c0-4067-11e9-8bad-9b1deb4d3b7d",
      "amount": 24250.00,
      "type": "FINAL",
      "paymentDate": "2026-11-05",
      "isPaid": false
    }
  ],
  "statusHistory": [
    { "currentStatus": "NOT_APPLIED", "dateChanged": "2026-10-01T10:15:00" },
    { "currentStatus": "DESIGNED", "dateChanged": "2026-10-04T12:30:00" },
    { "currentStatus": "ACQUIRED", "dateChanged": "2026-10-09T09:00:00" },
    { "currentStatus": "CUT", "dateChanged": "2026-10-15T16:45:00" },
    { "currentStatus": "ASSEMBLED", "dateChanged": "2026-10-22T18:20:00" }
  ],
  "users": [
    {
      "userId": "550e8400-e29b-41d4-a716-446655440000",
      "email": "cliente@correo.com",
      "phone": "5512345678",
      "legalRepresentative": "Juan Pérez"
    },
    {
      "userId": "660e8400-e29b-41d4-a716-446655440111",
      "email": "maestro@carpinteriamarqz.online",
      "phone": "5587654321",
      "legalRepresentative": "Maestro Carpintero Asignado"
    }
  ]
}
```

`statusHistory` se devuelve ordenado por `dateChanged` de forma descendente: el estado más reciente aparece primero y el más antiguo al final. Para renderizar una línea de progreso cronológica, el frontend debe invertir el arreglo antes de mostrarlo.

**Criterio de publicación del portafolio:** solo los proyectos cuyo estado sea `DELIVERED` deben aparecer en `/public/projectlist` y `/public/project/{id}`. La existencia de imágenes `PUBLIC` no es requisito para publicar el proyecto; la galería puede estar vacía.

El personal administra la decisión individual mediante `PUT /projects/{projectId}/portfolio-visibility`. El campo `visibleInPortfolio` inicia en `false` para que la publicación sea explícita. Aunque se habilite, un proyecto no aparece públicamente hasta estar en `DELIVERED`; si se deshabilita, deja de aparecer tanto en el listado como en su detalle público.

Ejemplo de request y respuesta:

```json
// PUT /projects/{projectId}/portfolio-visibility
{
  "visibleInPortfolio": true
}
```

```json
{
  "projectId": "660e8400-e29b-41d4-a716-446655440111",
  "status": "DELIVERED",
  "visibleInPortfolio": true
}
```

#### Caché de catálogos

Los catálogos de categorías, materiales, herrajes, colores y tags utilizan caché mediante `CatalogService`:

| Catálogo | Lectura cacheada | Invalidación |
| :--- | :--- | :--- |
| Categorías | `GET /categories/all` | Crear, actualizar o eliminar categoría |
| Materiales | `GET /materials/all` | Crear, actualizar o eliminar material |
| Herrajes | `GET /chapes/all` | Crear, actualizar o eliminar herraje |
| Colores | `GET /colors/all` | Crear, actualizar o eliminar color |
| Tags | `GET /tags/all` | Crear, actualizar o eliminar tag |

La configuración está declarada en `application.properties` con `spring.cache.type=simple` y los cinco nombres de caché explícitos. Es una caché local en memoria por instancia, sin TTL y sin sincronización entre réplicas; por ello no debe tratarse como fuente de verdad ni como almacenamiento persistente. Si el backend se escala horizontalmente, será necesario migrar a un proveedor compartido (por ejemplo Redis) o aceptar que cada instancia mantenga su propia caché.

#### Estándar de Manejo de Errores (RFC 9457 `ProblemDetail`)
Cualquier error de validación (`400`), falta de autenticación (`401`), permisos insuficientes (`403`) o recurso no encontrado (`404`) responde con el siguiente formato uniforme:
```json
{
  "type": "urn:problem-type:validation_error",
  "title": "VALIDATION_ERROR",
  "status": 400,
  "detail": "username: El correo o teléfono es requerido",
  "error": "VALIDATION_ERROR",
  "description": "username: El correo o teléfono es requerido",
  "timestamp": "2026-10-24T19:15:00Z"
}
```

---

## 5. Instrucciones para Google Stitch (Prompt Maestro de Generación UI/UX) 🚀

> **Copia y pega este bloque en Google Stitch:**
>
> "Genera la interfaz frontend web responsive para **'Carpintería Marqz (Los Compadres)'** siguiendo un sistema de diseño artesanal, robusto y de alta gama con la siguiente **paleta de colores exacta**:
> - `black-profundo` (`#191614`): Fondo base en Modo Oscuro y texto principal en Modo Claro.
> - `blue-oscuro` (`#22333B`): Header, Sidebar de `/admin`, Footer y tarjetas elevadas en Modo Oscuro.
> - `white-calido` (`#EAE0D5`): Fondo base en Modo Claro y texto primario en Modo Oscuro (usando `#F6F1EB` en tarjetas claras para contraste WCAG AAA).
> - `beige-miel` (`#C6AC8F`): Botones secundarios, badges de categorías/materiales y bordes suaves.
> - `marron-oscuro` (`#5E503F`): Textos secundarios, bordes de formularios e íconos en reposo.
> - `acent-vibrant` (`#B86C45`): CTA primario de conversión ('COTIZAR PROYECTO', 'ENVIAR', 'CREAR PROYECTO') y etapa actual en curso del pedido.
> - `persian-green` (`#009688`): Acción directa de soporte ('CHATEAR SOBRE ESTE PROYECTO'), etapas completadas en la barra de progreso y estado de pago liquidado (`isPaid: true`).
> Usa tipografía Serif para encabezados y Sans-serif moderna para controles UI.
>
> **1. Vistas Públicas:**
> - **Home:** Hero de alto impacto con CTAs 'COTIZAR PROYECTO' y 'VER GALERÍA', sección de filosofía artesanal, grilla de Proyectos Destacados conectada a `GET /public/projectlist?page=0&size=4` y sección de testimonios.
> - **Galería de Portafolio (`/galeria`):** Grilla paginada únicamente de proyectos `DELIVERED`, con filtros por categoría (`GET /categories/all`: Mesas, Closets, Cocinas Integrales, Puertas, Escritorios, etc.) y vista de detalle público (`GET /public/project/{id}`) con carrusel de imágenes. Un proyecto puede aparecer aunque su `gallery` esté vacía. El backend devuelve en cada elemento de `gallery` las rutas completas `thumbPath`, `medPath` y `filePath`; el frontend debe utilizarlas directamente como `src`, sin anteponer `/images/file/`. También muestra medidas (`size`), estilo, materiales, colores y herrajes (`chapes`), sin datos financieros ni personales.
> - **Contacto y Sobre Nosotros:** Historia del taller, formulario de contacto y mapa de ubicación.
> - **Autenticación (`/login`, `/signup` y `/forgot-password`):** Login unificado por correo o teléfono (`POST /auth/login`) que redirige según el rol (`CLIENT` hacia `/mi-proyecto`; `EMPLOYEE` y `ADMIN` hacia `/admin`), formulario de auto-registro (`POST /auth/signup` con validación de `projectId` y pre-registro previo) y recuperación de contraseña en 2 pasos con código OTP de 6 dígitos (`POST /auth/forgot-password` y `POST /auth/reset-password`).
>
> **2. Portal del Cliente (`/mi-proyecto` — Rol `CLIENT`):**
> - Lista de pedidos del cliente (`GET /projectusers/client?clientId={id}&type=IN_COURSE`) y vista de **Seguimiento de Pedido** alimentada por `GET /projects/{projectId}/details`.
> - Incluye: Tarjeta de especificaciones técnicas (materiales, colores, herrajes, medidas, fechas de inicio y entrega estimada), Tarjeta de Estado Financiero y Contrato (`numberPaymentPaid` de `numberPayment` pagos realizados, presupuesto total `budget`, desglose de pagos `FIRST`/`SECOND`/`FINAL` y descarga de contrato), Galería de fotografías de avance (`GET /projects/images/{projectId}`). Para estas imágenes el frontend construye `/images/file/{filename}_{thumb|med|orig}{ext}` usando `filename` y `ext` de cada elemento. También incluye **Línea de Progreso Interactiva (Status Bar)** mapeada a los estados reales (`NOT_APPLIED`, `DESIGNED` 'Diseño creado', `ACQUIRED` 'Adquiriendo materiales', `CUT` 'Haciendo cortes', `ASSEMBLED` 'Armando mueble', `FINISHED` 'Aplicando acabado / Listo', `DELIVERED` 'Mueble entregado') con íconos vectoriales y marcas de tiempo (`statusHistory`).
> - Agrega el botón primario flotante/destacado **'CHATEAR SOBRE ESTE PROYECTO'** conectado al teléfono del carpintero asignado.
>
> **3. Panel de Administración (`/admin` — Roles `EMPLOYEE` y `ADMIN`, Modo Oscuro):**
> - **Operación general (`EMPLOYEE` y `ADMIN`):** Dashboard de proyectos en curso, alta integral de proyectos (`POST /projects` consumiendo `GET /{catalogo}/all` en solo lectura), control de avance de la máquina de estados (`POST /projects/status`) con carga obligatoria de evidencia fotográfica (`POST /images` y `POST /projects/images/create` para fases `ASSEMBLED` y `FINISHED`), gestión de clientes y direcciones (`/users`), contratos (`/contracts`) y pagos (`POST /payments`, `PATCH /payments/{id}/pay`).
> - **Administración de Catálogos (`/admin/catalogos` — Exclusivo Rol `ADMIN`):** Vista restringida únicamente a usuarios con `role === 'ADMIN'` para crear, editar y eliminar (`POST`, `PUT`, `DELETE`) en `/categories`, `/materials`, `/chapes`, `/colors` y `/tags`, mostrando feedback ante errores `HTTP 400` por nombres/slugs duplicados o elementos asociados a proyectos existentes."
