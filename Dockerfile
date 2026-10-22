# syntax=docker/dockerfile:1

ARG BUILD_IMAGE=eclipse-temurin:25-jdk-noble
ARG RUNTIME_IMAGE=eclipse-temurin:25-jdk-noble

# -----------------------------------------------------------------------------
# Stage 1: Build & Layer Extraction
# -----------------------------------------------------------------------------
FROM ${BUILD_IMAGE} AS builder
WORKDIR /workspace

# 1. Copiar configuración de Maven y wrapper para cachear dependencias
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x ./mvnw && ./mvnw dependency:go-offline -B || true

# 2. Copiar código fuente y compilar el fat JAR
COPY src/ src/
RUN ./mvnw clean package -DskipTests -B

# 3. Extraer en capas con el modo tools de Spring Boot 4 (separa lib/ de app.jar)
RUN java -Djarmode=tools -jar target/compadres-api-*.jar extract \
    --application-filename app.jar \
    --destination extracted

# -----------------------------------------------------------------------------
# Stage 2: Runtime Image (Híbrido: Local y Producción con Doppler)
# -----------------------------------------------------------------------------
FROM ${RUNTIME_IMAGE} AS runtime
WORKDIR /app

# Instalar utilidades del sistema, curl para healthcheck y Doppler CLI oficial
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl gnupg ca-certificates apt-transport-https && \
    curl -sLf --retry 3 --tlsv1.2 --proto "=https" 'https://packages.doppler.com/public/cli/gpg.DE2A7741A397C129.key' | gpg --dearmor -o /usr/share/keyrings/doppler-archive-keyring.gpg && \
    echo "deb [signed-by=/usr/share/keyrings/doppler-archive-keyring.gpg] https://packages.doppler.com/public/cli/deb/debian any-version main" | tee /etc/apt/sources.list.d/doppler-cli.list && \
    apt-get update && \
    apt-get install -y --no-install-recommends doppler && \
    rm -rf /var/lib/apt/lists/* && \
    groupadd -g 10001 compadres && \
    useradd -u 10001 -g compadres -m -s /bin/bash compadres

# Copiar dependencias y artefacto de la aplicación
COPY --from=builder --chown=compadres:compadres /workspace/extracted/lib ./lib
COPY --from=builder --chown=compadres:compadres /workspace/extracted/app.jar ./app.jar

USER compadres:compadres

# Variables de configuración por defecto
ENV SERVER_PORT_BACK=8080 \
    SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:+UseZGC -XX:+ExitOnOutOfMemoryError" \
    DOPPLER_CONFIG_DIR=/tmp/.doppler

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD curl -fsS http://localhost:${SERVER_PORT_BACK}/actuator/health | grep -q 'UP' || exit 1

# Entrypoint híbrido:
# - En Producción (NAS con DOPPLER_TOKEN): Descarga los secretos y arranca con doppler run
# - En Local (sin DOPPLER_TOKEN): Arranca directamente con java -jar
ENTRYPOINT ["sh", "-c", "if [ -n \"$DOPPLER_TOKEN\" ]; then echo '>> [ENTRYPOINT] Modo Producción: DOPPLER_TOKEN detectado. Descargando secretos con Doppler...'; exec doppler run --preserve-env=SERVER_PORT_BACK -- java $JAVA_OPTS -jar app.jar; else echo '>> [ENTRYPOINT] Modo Local/Estándar: Iniciando aplicación directamente...'; exec java $JAVA_OPTS -jar app.jar; fi"]
