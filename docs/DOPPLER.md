# Guía de Gestión de Secretos con Doppler — Compadres API

Esta guía resume todo el flujo de trabajo, configuración y lecciones aprendidas al integrar **Doppler** tanto en desarrollo local como en producción (NAS Ugreen con Docker).

---

## 1. Filosofía de Doppler: Cero Archivos `.env`

* **El problema de los archivos `.env`:** Suelen terminar commiteados por error en Git, quedan en texto plano en discos duros de servidores o se desincronizan entre desarrolladores.
* **La solución de Doppler:** Los secretos viven centralizados y versionados en la nube. Al ejecutar la aplicación, Doppler los inyecta **únicamente en la memoria RAM** del proceso en tiempo real, sin tocar el disco.

---

## 2. Archivo de Configuración del Proyecto (`doppler.yaml`)

En la raíz del proyecto existe el archivo [`doppler.yaml`](../doppler.yaml) para vincular automáticamente la carpeta con el proyecto y entorno por defecto:

```yaml
setup:
  - project: compadres-api
    config: dev
```

Al estar este archivo presente:
* Solo ejecutas `doppler setup` una vez en tu terminal y Doppler detectará el proyecto sin tener que seleccionarlo manualmente en cada terminal.

---

## 3. Comandos Esenciales de Doppler CLI

| Acción | Comando |
| :--- | :--- |
| **Autenticarte** | `doppler login` |
| **Vincular proyecto local** | `doppler setup` |
| **Verificar configuración actual** | `doppler configure` |
| **Consultar secretos en consola** | `doppler secrets` |
| **Establecer un secreto** | `doppler secrets set CLAVE='valor'` *(usar comillas simples)* |
| **Subida masiva desde plantilla** | `doppler secrets upload .env.example` |
| **Descarga a `.env` (solo si es indispensable)** | `doppler secrets download --no-file --format env > .env` |

---

## 4. Flujo de Trabajo en Desarrollo Local

### Opción A: Directo con Maven (Sin Docker)
Inyecta las variables de entorno de Doppler en memoria y levanta Spring Boot:
```bash
doppler run -- ./mvnw spring-boot:run
```

### Opción B: Con Docker Compose (Sin archivos `.env`)
Doppler lee las variables de la nube, las pasa a la memoria de `docker compose`, y éste sustituye las variables en [`compose.yaml`](../compose.yaml):
```bash
doppler run -- docker compose up -d --build
```

---

## 5. Flujo de Producción (NAS Ugreen / Contenedores Autónomos)

En una NAS o servidor gestionado por interfaz gráfica, no conviene instalar la CLI de Doppler en el sistema operativo del host (las actualizaciones de firmware de UGOS pueden borrarla).

### La Solución: Dockerfile Híbrido
La imagen [`Dockerfile`](../Dockerfile) incluye la CLI oficial de Doppler y cuenta con un `ENTRYPOINT` condicional:

```sh
if [ -n "$DOPPLER_TOKEN" ]; then
    # Modo Producción: Detecta el token y descarga los secretos en RAM
    exec doppler run -- java $JAVA_OPTS -jar app.jar
else
    # Modo Local / CI: Arranca directamente con variables del entorno
    exec java $JAVA_OPTS -jar app.jar
fi
```

### Configuración en la NAS:
1. Ve a [dashboard.doppler.com](https://dashboard.doppler.com) → Proyecto `compadres-api` → Entorno `prd` → Pestaña **Access**.
2. Genera un **Service Token** (`dp.st.prd.xxxxxxxxxxxx`).
3. En la app de Docker de la NAS (o en su Compose), configuras **una sola variable**:
   ```yaml
   services:
     compadres-api:
       image: tu-registro/compadres-api:latest
       container_name: compadres-api
       restart: always
       ports:
         - "8080:8080"
       environment:
         - DOPPLER_TOKEN=dp.st.prd.xxxxxxxxxxxx
   ```

---

## 6. Variables Críticas del Proyecto y Aliasing

En [`application.properties`](../src/main/resources/application.properties) y [`compose.yaml`](../compose.yaml) se configuró soporte de alias para admitir tanto nombres de convención Java como de contenedores estándar:

| Secreto Doppler | Alias Alternativo | Descripción |
| :--- | :--- | :--- |
| `POSTGRE_SQL_URI` | `POSTGRES_URL` | URL JDBC (`jdbc:postgresql://host:puerto/bd`) |
| `POSTGRE_SQL_USER` | `POSTGRES_USER` | Usuario de PostgreSQL |
| `POSTGRE_SQL_PASSWORD` | `POSTGRES_PASSWORD` | Contraseña de PostgreSQL |
| `MINIO_ENDPOINT` | `MINIO_URL` | URL de la API de MinIO (`http://host:9000`) |
| `MINIO_ACCESS_KEY` | — | Clave de acceso a MinIO |
| `MINIO_SECRET_KEY` | — | Clave secreta de MinIO |
| `MINIO_BUCKET_NAME` | — | Nombre del bucket (`imagenes-carpinteria`) |
| `JWT_SECRET` | — | Clave HMAC de mínimo 32 bytes para HS256 |
| `JWT_EXPIRATION_MS` | — | Tiempo de vida del token en ms (ej: `86400000`) |
| `ALLOWED_ORIGINS` | — | Orígenes CORS permitidos separados por coma |

---

## 7. Errores Comunes y Lecciones Aprendidas (Troubleshooting)

### ⚠️ 1. Trampa de Bash: Expansión de variables con `$`
* **Error:** Si ejecutas `doppler secrets set CLAVE="miPass$123"`, Bash interpreta `$123` como una variable de shell vacía y Doppler almacena únicamente `"miPass"`.
* **Solución:** Siempre usa **comillas simples** en consola:
  ```bash
  doppler secrets set POSTGRE_SQL_PASSWORD='miPass$123'
  ```
  *(O pega la contraseña directamente en la interfaz web de Doppler).*

### ⚠️ 2. Trampa de PostgreSQL: Mayúsculas y Minúsculas (`rootPablo` vs `rootpablo`)
* **Error:** `FATAL: password authentication failed for user "rootPablo"`.
* **Causa:** En PostgreSQL, si creas un usuario sin comillas (`CREATE USER rootPablo ...`), el motor lo convierte a minúsculas (`rootpablo`). Al conectarse Spring Boot buscando exactamente `"rootPablo"`, PostgreSQL no encuentra el rol y rechaza la conexión.
* **Solución:**
  * En Doppler pon siempre el usuario en **minúsculas** (`rootpablo`).
  * O en PostgreSQL crea/renombra el usuario con comillas dobles:
    ```sql
    ALTER USER "rootpablo" RENAME TO "rootPablo";
    ```

### ⚠️ 3. Resolución de Host en Docker
* **Error:** `java.net.UnknownHostException: postgres` o `localhost`.
* **Causa:** Dentro de un contenedor Docker, `localhost` es el propio contenedor, no la máquina host.
* **Solución:**
  * Si te conectas a una IP de tu red LAN, usa la IP directa (ej: `192.168.100.100`).
  * Si te conectas a un servicio corriendo en el mismo host que Docker, usa `host.docker.internal` (soportado gracias a `extra_hosts: ["host.docker.internal:host-gateway"]`).

### ⚠️ 4. Spring Boot 4 y Jackson 3
* **Error:** `No qualifying bean of type 'com.fasterxml.jackson.databind.ObjectMapper'`.
* **Causa:** Spring Boot 4.1 migró a Jackson 3 (`tools.jackson.*`).
* **Solución:** Actualizar los imports a:
  ```java
  import tools.jackson.databind.ObjectMapper;
  import tools.jackson.core.type.TypeReference;
  ```
