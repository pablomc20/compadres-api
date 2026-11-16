# Especificación Técnica y Documentación del Producto Web: Carpintería Marqz (Los Compadres)

Esta documentación consolida los requerimientos funcionales, de diseño UI/UX y de integración técnica del sitio web y plataforma de gestión para **Carpintería Marqz / Los Compadres**, alineada al 100% con los contratos reales del backend **`compadres-api` (Spring Boot 4.1.1 + Java 25 LTS)** y estructurada para utilizarse como especificación de entrada en **Google Stitch** o desarrollo frontend moderno.

---

## 1. Resumen Ejecutivo del Proyecto 🪵

* **Nombre Comercial / Proyecto:** Carpintería Marqz (*Carpintería Los Compadres*)
* **Dominio Principal:** `carpinteriamarqz.online`
* **Backend API:** `compadres-api` (Monolito modular con Spring Modulith 2.1, PostgreSQL, MinIO y JWT)
* **Propósito:** Desarrollar una aplicación web profesional con tres experiencias integradas y control de acceso basado en 3 roles (`CLIENT`, `EMPLOYEE`, `ADMIN`):
  1. **Sitio Público y Portafolio Digital:** Exhibir la calidad artesanal de los trabajos en madera, filtrar proyectos terminados (`GET /{catalogo}/all` públicos con caché) y captar prospectos mediante contacto directo y auto-registro.
  2. **Portal del Cliente (`/mi-proyecto` / `/client` — Rol `CLIENT`):** Permitir a los clientes autenticados consultar en tiempo real el avance de fabricación de sus muebles, historial de estados, galería de avance, contrato y estado financiero de sus pagos.
  3. **Panel de Administración (`/admin` — Roles `EMPLOYEE` y `ADMIN`):**
     * **Operación general (`EMPLOYEE` y `ADMIN`):** Gestionar clientes, direcciones, alta de proyectos, máquina de estados de fabricación, carga de fotografías en MinIO, contratos y pagos (consumiendo los catálogos en modo lectura).
     * **Administración de Catálogos (Exclusivo `ADMIN`):** Crear, editar y eliminar elementos en los 5 catálogos maestros (`/categories`, `/materials`, `/chapes`, `/colors`, `/tags`) con invalidación automática de caché.
* **Público Objetivo:** Clientes residenciales y comerciales que buscan proyectos de carpintería personalizados, robustos y de alta gama.

---

## 2. Guía de Estilo y Sistema de Diseño 🎨

### 2.1 Identidad Visual y Paleta de Colores Oficial

* **Estilo General:** Profesional, robusto, limpio y artesanal. Transmite solidez, excelencia técnica y pasión por el detalle combinando tonos nobles de taller de ebanistería con contrastes arquitectónicos modernos.
* **Paleta de Colores Oficial (Design Tokens):**

| Token | Nombre | Hex | RGB | Rol Principal en la Interfaz |
| :--- | :--- | :---: | :---: | :--- |
| `--color-black-profundo` | **Black Profundo** | `#191614` | `25, 22, 20` | Fondo base en **Modo Oscuro** (`/admin`) y color de tipografía principal en **Modo Claro** (sustituye al `#000` puro por un tono carbón/madera quemada). |
| `--color-blue-oscuro` | **Blue Oscuro** | `#22333B` | `34, 51, 59` | Superficies estructurales (Header, Sidebar de `/admin`, Footer, tarjetas elevadas en modo oscuro y encabezados secundarios). |
| `--color-white-calido` | **White Cálido** | `#EAE0D5` | `234, 224, 213` | Fondo principal (canvas) en **Modo Claro** y color de texto primario en **Modo Oscuro**. |
| `--color-beige-miel` | **Beige Miel** | `#C6AC8F` | `198, 172, 143` | Botones secundarios, bordes sutiles, chips de categorías/materiales, fondos de secciones destacadas y textos secundarios en modo oscuro. |
| `--color-marron-oscuro` | **Marrón Oscuro** | `#5E503F` | `94, 80, 63` | Textos secundarios en modo claro, bordes de inputs/tablas, íconos en reposo y contenedores de acento terroso. |
| `--color-acent-vibrant` | **Acent Vibrant** | `#B86C45` | `184, 108, 69` | **CTA Primario de Marca** (`"COTIZAR PROYECTO"`, `"ENVIAR"`), fase activa en la barra de estado (`Status Bar`), enlaces activos y estados *focus*. |
| `--color-persian-green` | **Persian Green** | `#009688` | `0, 150, 136` | **Acción Directa / Éxito Operativo** (`"CHATEAR SOBRE ESTE PROYECTO"`, etapas completadas del pedido, indicadores de pago liquidado `isPaid: true`). |

> [!TIP]
> **Recomendaciones Expertas UI/UX para Elevación, Contraste (WCAG AA/AAA) y Semántica:**
> 1. **Superficie de Tarjetas en Modo Claro (`--surface-card-light: #F6F1EB`):** Como el fondo principal es `white-calido` (`#EAE0D5`), se recomienda usar un marfil ligeramente más claro (`#F6F1EB`) para las tarjetas de proyectos, modales e inputs. Esto genera separación visual inmediata (*depth elevation*) sin depender de sombras pesadas y eleva el contraste del texto `#191614` a **14.8:1 (WCAG AAA)**.
> 2. **Jerarquía de Doble Acento sin Competencia Visual:**
>    * Usa **`acent-vibrant` (`#B86C45` — Cobre/Caoba)** para todas las acciones de **conversión y navegación primaria** (`"COTIZAR PROYECTO"`, `"GUARDAR PROYECTO"`, paso actual en fabricación).
>    * Reserva **`persian-green` (`#009688`)** para **confirmación financiera, progreso completado y contacto en vivo** (`"CHATEAR SOBRE ESTE PROYECTO"`, badge `"PAGADO"`, pasos previos superados en el `Status Bar`).
> 3. **Estados Semánticos Armonizados con Maderas:**
>    * *Éxito (`--status-success`):* `#009688` (`persian-green`) con fondo `rgba(0, 150, 136, 0.14)`.
>    * *Advertencia / Pendiente (`--status-warning`):* `#D4942A` (Ocre miel intenso, para cuentas con `active: false` o pagos pendientes).
>    * *Error / Bloqueo (`--status-danger`):* `#B84A39` (Rojo arcilla, armónico con `#B86C45`, para errores RFC 9457 `400` / `403`).
> 4. **Variables CSS listas para producción:**

```css
:root {
  /* Paleta Base */
  --blue-oscuro: #22333B;
  --black-profundo: #191614;
  --white-calido: #EAE0D5;
  --beige-miel: #C6AC8F;
  --marron-oscuro: #5E503F;
  --acent-vibrant: #B86C45;
  --persian-green: #009688;

  /* Tema Claro (Sitio Público y Portal Cliente por defecto) */
  --bg-canvas: #EAE0D5;
  --bg-surface: #F6F1EB;
  --bg-structural: #22333B;
  --text-primary: #191614;
  --text-secondary: #5E503F;
  --border-subtle: #C6AC8F;
}

.dark {
  /* Tema Oscuro (Panel /admin por defecto y toggle en sitio público) */
  --bg-canvas: #191614;
  --bg-surface: #22333B;
  --bg-surface-alt: #26211E;
  --text-primary: #EAE0D5;
  --text-secondary: #C6AC8F;
  --border-subtle: #5E503F;
}
```

* **Tipografía:**
  * **Títulos / Encabezados:** Fuente *Serif* con carácter (ej. *Playfair Display*, *Merriweather* o *Fraunces*) en color `#191614` (claro) o `#EAE0D5` (oscuro) para comunicar artesanía y tradición.
  * **Cuerpo y Textos UI:** Fuente *Sans-serif* moderna (ej. *Inter* o *Plus Jakarta Sans*) para máxima legibilidad en tablas, formularios y métricas.

### 2.2 Componentes de Interfaz (UI System)

* **Botones:**
  * *Primary Button (Conversión / Acción Principal):* Fondo `acent-vibrant` (`#B86C45`) con texto `#EAE0D5` / blanco en negrita (`"COTIZAR PROYECTO"`, `"ENVIAR"`, `"CREAR PROYECTO"`), *hover* oscurecido un 8% (`#9E5936`).
  * *Direct Support / Success Button:* Fondo `persian-green` (`#009688`) con texto blanco (`"CHATEAR SOBRE ESTE PROYECTO"`, `"REGISTRAR PAGO"`).
  * *Secondary Button:* Fondo `beige-miel` (`#C6AC8F`) con texto `black-profundo` (`#191614`) y borde sutil `#5E503F`.
  * *Tertiary / Ghost Button:* Fondo transparente, borde `marron-oscuro` (`#5E503F`) y texto `#5E503F` (modo claro) o `#C6AC8F` (modo oscuro).
* **Línea de Progreso del Pedido (Status Bar — Máquina de Estados Real):**
  Indicador cronológico interactivo con íconos vectoriales conectado directamente al enum `ProjectStatus` del backend y al arreglo `statusHistory` (`currentStatus`, `dateChanged`):
  * *Etapas completadas:* Nodo e ícono en `persian-green` (`#009688`) con línea conectora sólida.
  * *Etapa actual en curso:* Nodo destacado en `acent-vibrant` (`#B86C45`) con anillo de pulso suave (`ring`).
  * *Etapas futuras:* Nodo en `beige-miel` (`#C6AC8F`) / `marron-oscuro` (`#5E503F`) con línea conectora punteada.

| Paso UI | Valor API (`ProjectStatus`) | Etiqueta en UI | Mensaje al Cliente (`statusMessage`) | Ícono Sugerido | Regla de Negocio en API |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **0** | `NOT_APPLIED` | **En planeación** | *Se ha iniciado el proceso de diseño del proyecto* | Boceto / Compás | Estado inicial al crear el proyecto |
| **1** | `DESIGNED` | **Diseño creado** | *Estamos en proceso de adquisición de materiales para el proyecto* | Regla y lápiz | Avanza desde `NOT_APPLIED` |
| **2** | `ACQUIRED` | **Adquiriendo materiales** | *Se están realizando todos los cortes de madera* | Vigas de madera | Avanza desde `DESIGNED` |
| **3** | `CUT` | **Haciendo cortes** | *El proyecto está en proceso de ensamblaje* | Serrucho / Sierra | Avanza desde `ACQUIRED` |
| **4** | `ASSEMBLED` | **Armando mueble** | *El proyecto ha sido ensamblado* | Martillo / Ensamble | **Exige adjuntar imagen** tipo `PROGRESS` |
| **5** | `FINISHED` | **Aplicando acabado / Listo** | *El mueble está listo para ser entregado / instalado* | Brocha / Barniz | **Exige adjuntar imagen** tipo `FINAL` |
| **6** | `DELIVERED` | **Mueble entregado** | *Tu mueble ha sido entregado / instalado* | Mueble / Cajonera | Cierre del flujo ordinario |
| *Esp.* | `REPAIRED` | **Garantía / Reparado** | *El mueble ha sido reparado* | Escudo / Herramienta | Estado especial de post-venta (`GARANTY`) |

> [!IMPORTANT]
> Cuando el personal (`EMPLOYEE` / `ADMIN`) avanza el proyecto a `ASSEMBLED` o `FINISHED` mediante `POST /projects/status`, el frontend debe obligar a subir primero al menos una fotografía (`POST /images`) y enviar sus UUIDs en `imagesIds`, ya que el backend valida la evidencia fotográfica obligatoria.

---

## 3. Arquitectura de la Información y Secciones del Sitio 🏗️

### 3.1 Página de Inicio (Home — Pública)

1. **Header de Bienvenida (Hero Section):**
   * Mensaje impactante con fotografías de alta resolución (taller o proyectos terminados).
   * **Call to Action (CTA) Principal:** Botón primario `"COTIZAR PROYECTO"` y secundario `"VER GALERÍA"`.
2. **Introducción y Filosofía:**
   * Bloque editorial enfocado en la pasión por la madera, selección de maderas finas (Parota, Nogal, Encino, Cedro) y atención meticulosa al detalle.
3. **Proyectos Destacados:**
   * Grilla alimentada por `GET /public/projectlist?page=0&size=4` mostrando tarjetas con miniatura optimizada (`thumbPath` / `medPath`), categoría, estilo y acceso rápido al detalle público.
4. **Testimonios:**
   * Reseñas de clientes satisfechos para generar prueba social y confianza.

### 3.2 Galería de Proyectos / Portafolio Público (`/galeria`)

* **Consumo de Datos:** `GET /public/projectlist?page={page}&size={size}` y `GET /categories/all` / `GET /tags/all`.
* **Filtros Visuales y Categorías Reales en Base de Datos:**
  * **Agrupación Principal en UI:**
    * *Muebles Residenciales:* Mesas, Sillas, Escritorios, Closets, Camas, Burós, Cómodas, Libreros, Repisas, Muebles de TV, Alacenas, Cocinas Integrales.
    * *Estructuras y Carpintería Arquitectónica:* Puertas, Barras.
    * *Comercial y Proyectos Mixtos (Madera + Metal/Vidrio):* Recepciones, Mostradores, estilos Industrial/Moderno.
* **Vista de Detalle Público (`/galeria/:id`):**
  * Alimentada por `GET /public/project/{id}` (`PublicProjectResponse`).
  * Muestra carrusel en alta resolución (`gallery`: `filePath`, `medPath`, `thumbPath` servidos desde `/images/file/{filename}`), medidas (`size`), estilo (`style`), categoría (`category`), materiales (`materials`), colores (`colors`), herrajes (`chapes`) y notas adicionales (`additionals`).
  * **Privacidad por diseño:** Esta vista **no expone** contratos, montos, pagos ni datos personales del cliente.

### 3.3 Autenticación, Registro y Recuperación de Contraseña (`/login`, `/signup`, `/forgot-password`)

* **Inicio de Sesión (`/login`):**
  * Consume `POST /auth/login` enviando `username` (acepta **correo electrónico o teléfono**) y `password`.
  * Al autenticar, guarda el JWT (`token`) y redirige según `role`:
    * `CLIENT` → Portal de Seguimiento (`/mi-proyecto`).
    * `EMPLOYEE` / `ADMIN` → Panel de Administración (`/admin`, habilitando la sección de Catálogos solo cuando `role === 'ADMIN'`).
* **Auto-registro de Clientes (`/signup`):**
  * Consume `POST /auth/signup` enviando `name`, `email`, `phone`, `password` y **`projectId`** (ID de uno de los proyectos asignados al cliente).
  * El backend valida que exista un pre-registro previo con ese correo o teléfono y que el `projectId` le pertenezca; de lo contrario, pide contactar al administrador.
  * Si es válido, la cuenta queda **activa inmediatamente** (`active: true`, `enabled = true`) y permite al cliente ser redirigido a `/login` para iniciar sesión de forma directa con su usuario y contraseña.
* **Recuperación de Contraseña por Código OTP (`/forgot-password`):**
  1. **Paso 1 (Solicitar código):** El usuario ingresa su correo o teléfono y consume `POST /auth/forgot-password` (`{"username": "..."}`). El backend valida que la cuenta esté activa, invalida códigos anteriores y genera un código numérico OTP de **6 dígitos** con vigencia de **15 minutos**.
  2. **Paso 2 (Restablecer contraseña):** El usuario ingresa el código de 6 dígitos (`code`) y su nueva contraseña (`newPassword`, mín. 8 caracteres) en `POST /auth/reset-password`. Cuenta con un máximo de **3 intentos** antes de que el código se bloquee automáticamente. Al completarse, redirige a `/login`.
* **Activación de Cuentas y Verificación de Correo (`/auth/otp/send`, `/auth/otp/verify`):**
  1. **Solicitud de OTP (`POST /auth/otp/send`):** Envía un código OTP de **6 dígitos** al correo electrónico (con vigencia de 15 minutos y cooldown de 60 segundos). Puede invocarse de forma pública enviando `{"email": "..."}` o autenticada tomando el correo de la sesión.
  2. **Validación de OTP (`POST /auth/otp/verify`):** El usuario digita el código de 6 dígitos (`{"email": "...", "code": "123456"}`). Si es válido, se activa la cuenta (`enabled = TRUE`) y se marca el correo como verificado (`email_verified = TRUE`), desbloqueando el canal de notificaciones por correo.

### 3.4 Portal del Cliente: Seguimiento de Pedido (`/mi-proyecto` y `/mi-proyecto/:projectId`)

* **Mis Proyectos:** Lista los pedidos del cliente autenticado mediante `GET /projectusers/client?clientId={userId}&type={IN_COURSE|NEW|FINISHED}` mostrando título, fecha estimada, días restantes (`daysRemaining`) y estatus actual.
* **Canal y Preferencias de Notificaciones por Correo:**
  * **Estado Inhabilitado (`emailVerified === false`):** Si el cliente no ha verificado su correo, la sección y switch de recepción de notificaciones por correo debe mostrarse **deshabilitada/inhabilitada**.
  * **Mensaje de advertencia / Call-to-action en UI:** Debe mostrarse un mensaje informativo:
    > ✉️ *"Verifica tu correo electrónico para recibir notificaciones y fotos de avance directo en tu bandeja de entrada."*
  * **Acción de Verificación:** Un botón adyacente *"Verificar correo"* despliega un modal donde el cliente solicita el código OTP (`POST /auth/otp/send`) y lo ingresa (`POST /auth/otp/verify`). Al completarse, el estado del cliente pasa a `emailVerified: true` y el switch de notificaciones se desbloquea de inmediato.
  * **Regla de Despacho de Correos:** El cliente recibirá notificaciones por correo **únicamente** cuando su proyecto pase a estatus **`FINISHED`** (mueble terminado y listo) o **`DELIVERED`** (mueble entregado) y **siempre que el personal haya adjuntado fotografías**. Para el resto de los estados o si no se adjuntaron fotos, solo se genera la notificación in-app en la campana de notificaciones.
* **Vista Detalle del Pedido (`GET /projects/{projectId}/details`):**
  * **Tarjeta de Especificaciones Técnicas (`project`):** Muestra título, estilo (`style`), dimensiones (`size`, ej. `100cm x 200cm x 60cm`), categoría, materiales (`materials`), colores (`colors`), herrajes (`chapes`), fecha de inicio (`startDate`) y entrega estimada (`endDate`) / real (`realEndDate`).
  * **Línea de Avance Interactiva (`statusHistory` + `project.status`):** Renderiza las fases de fabricación indicando la fecha y hora exacta (`dateChanged`) en que se completó cada etapa.
  * **Estado Financiero y Contrato (`contract` + `payments`):**
    * Indicador visual de progreso de pagos: *"Se ha realizado `numberPaymentPaid` de `numberPayment` pagos"* y presupuesto total (`budget`).
    * Desglose de pagos (`FIRST`, `SECOND`, `FINAL`) con monto (`amount`), fecha (`paymentDate`) y estado (`isPaid`), más enlace de descarga al contrato (`fileUrl`).
  * **Galería de Avance del Cliente:**
    * Consume `GET /projects/images/{projectId}` (muestra fotografías con visibilidad `CLIENT` y `PUBLIC` clasificadas por etapa: `INITIAL`, `PROGRESS`, `FINAL`, `GARANTY`).
  * **Soporte Directo Contextual:**
    * Botón destacado `"CHATEAR SOBRE ESTE PROYECTO"` que toma los datos del empleado asignado en `users` (`phone`) y el `title` del proyecto para abrir conversación directa por WhatsApp (`https://wa.me/...`).

### 3.5 Sección "Sobre Nosotros" y Página de Contacto (`/nosotros`, `/contacto`)

* **Sobre Nosotros:** Enfoque en la excelencia artesanal, maderas seleccionadas, herrajes de cierre suave/telescópicos y acabados de precisión.
* **Contacto:** Formulario interactivo (*Nombre, Email, Teléfono, Asunto y Mensaje*), datos de contacto directo y mapa integrado de Google Maps con la ubicación del taller.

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
| `GET` | `/public/projectlist` | Público | `?page=0&size=10` | `PublicProjectPageResponse` | Lista paginada de proyectos para la galería pública. |
| `GET` | `/public/project/{id}` | Público | `id` (UUID) | `PublicProjectResponse` | Detalle público de proyecto con galería `PUBLIC` (sin datos sensibles). |
| `GET` | `/images/file/{filename}` | Público | `filename` (o vía `/file/{filename}`) | `byte[]` (`image/*`) | Sirve el archivo binario desde MinIO con caché (`max-age=86400`). |

#### C. Proyectos y Seguimiento (`/projects`, `/projectusers`)

| Método | Ruta | Acceso | Request / Params | Respuesta | Descripción |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/projects` | `EMPLOYEE` / `ADMIN` | `CreateProjectRequest` | `CreateProjectResponse` (`201`) | Crea un proyecto completo con catálogos, contrato y pagos. |
| `GET` | `/projects/{projectId}/details` | `EMPLOYEE` / `ADMIN` o Participante | `projectId` (UUID) | `ProjectDetailsResponse` | Detalle integral: proyecto, contrato, pagos, historial de estados y usuarios. |
| `GET` | `/projects/status/{projectId}` | `EMPLOYEE` / `ADMIN` o Participante | `projectId` (UUID) | `ProjectStatusResponse` | Devuelve el estatus actual (`{"status": "CUT"}`). |
| `POST` | `/projects/status` | `EMPLOYEE` / `ADMIN` | `ChangeStatusProjectRequest` | `204 No Content` | Avanza el proyecto al siguiente estado en la máquina de estados. |
| `GET` | `/projects/images/{projectId}` | `EMPLOYEE` / `ADMIN` o Participante | `?type=PROGRESS` (opc.) | `List<ProjectImageResponse>` | Lista imágenes del proyecto filtradas según el rol del usuario. |
| `POST` | `/projects/images/create` | `EMPLOYEE` / `ADMIN` | `ProjectImageRequest` | `204 No Content` | Vincula una imagen subida en `/images` a un proyecto con tipo y visibilidad. |
| `GET` | `/projectusers/client` | `EMPLOYEE` / `ADMIN` o Titular | `?clientId={uuid}&type={IN_COURSE\|NEW\|FINISHED}` | `List<ProjectUserResponse>` | Lista los proyectos de un cliente para su portal de seguimiento. |
| `GET` | `/projectusers/employee` | `EMPLOYEE` / `ADMIN` o Titular | `?employeeId={uuid}&type={IN_COURSE\|NEW\|FINISHED}` | `List<ProjectUserResponse>` | Lista los proyectos asignados a un empleado. |
| `GET` | `/projects/{employeeId}/details-client` | `EMPLOYEE` / `ADMIN` | `employeeId` (UUID) | `List<DetailsClientResponse>` | Cartera de proyectos/clientes asignados al empleado. |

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
  "message": "Se ha generado un código de verificación de 6 dígitos con vigencia de 15 minutos.",
  "expiresInMinutes": 15,
  "resetCode": "482910"
}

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
      "filePath": "comedor-parota-full.jpg",
      "medPath": "med_comedor-parota-full.jpg",
      "thumbPath": "thumb_comedor-parota-full.jpg",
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
*(Para renderizar cada imagen en un tag `<img>`, el frontend construye la URL `/images/file/{thumbPath}`, `/images/file/{medPath}` o `/images/file/{filePath}`).*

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
> - **Galería de Portafolio (`/galeria`):** Grilla paginada con filtros por categoría (`GET /categories/all`: Mesas, Closets, Cocinas Integrales, Puertas, Escritorios, etc.) y vista de detalle público (`GET /public/project/{id}`) con carrusel de imágenes servidas desde `/images/file/{filename}`, medidas (`size`), estilo, materiales, colores y herrajes (`chapes`), sin mostrar datos financieros ni personales.
> - **Contacto y Sobre Nosotros:** Historia del taller, formulario de contacto y mapa de ubicación.
> - **Autenticación (`/login`, `/signup` y `/forgot-password`):** Login unificado por correo o teléfono (`POST /auth/login`) que redirige según el rol (`CLIENT` hacia `/mi-proyecto`; `EMPLOYEE` y `ADMIN` hacia `/admin`), formulario de auto-registro (`POST /auth/signup` con validación de `projectId` y pre-registro previo) y recuperación de contraseña en 2 pasos con código OTP de 6 dígitos (`POST /auth/forgot-password` y `POST /auth/reset-password`).
>
> **2. Portal del Cliente (`/mi-proyecto` — Rol `CLIENT`):**
> - Lista de pedidos del cliente (`GET /projectusers/client?clientId={id}&type=IN_COURSE`) y vista de **Seguimiento de Pedido** alimentada por `GET /projects/{projectId}/details`.
> - Incluye: Tarjeta de especificaciones técnicas (materiales, colores, herrajes, medidas, fechas de inicio y entrega estimada), Tarjeta de Estado Financiero y Contrato (`numberPaymentPaid` de `numberPayment` pagos realizados, presupuesto total `budget`, desglose de pagos `FIRST`/`SECOND`/`FINAL` y descarga de contrato), Galería de fotografías de avance (`GET /projects/images/{projectId}`) y **Línea de Progreso Interactiva (Status Bar)** mapeada a los estados reales (`NOT_APPLIED`, `DESIGNED` 'Diseño creado', `ACQUIRED` 'Adquiriendo materiales', `CUT` 'Haciendo cortes', `ASSEMBLED` 'Armando mueble', `FINISHED` 'Aplicando acabado / Listo', `DELIVERED` 'Mueble entregado') con íconos vectoriales y marcas de tiempo (`statusHistory`).
> - Agrega el botón primario flotante/destacado **'CHATEAR SOBRE ESTE PROYECTO'** conectado al teléfono del carpintero asignado.
>
> **3. Panel de Administración (`/admin` — Roles `EMPLOYEE` y `ADMIN`, Modo Oscuro):**
> - **Operación general (`EMPLOYEE` y `ADMIN`):** Dashboard de proyectos en curso, alta integral de proyectos (`POST /projects` consumiendo `GET /{catalogo}/all` en solo lectura), control de avance de la máquina de estados (`POST /projects/status`) con carga obligatoria de evidencia fotográfica (`POST /images` y `POST /projects/images/create` para fases `ASSEMBLED` y `FINISHED`), gestión de clientes y direcciones (`/users`), contratos (`/contracts`) y pagos (`POST /payments`, `PATCH /payments/{id}/pay`).
> - **Administración de Catálogos (`/admin/catalogos` — Exclusivo Rol `ADMIN`):** Vista restringida únicamente a usuarios con `role === 'ADMIN'` para crear, editar y eliminar (`POST`, `PUT`, `DELETE`) en `/categories`, `/materials`, `/chapes`, `/colors` y `/tags`, mostrando feedback ante errores `HTTP 400` por nombres/slugs duplicados o elementos asociados a proyectos existentes."
