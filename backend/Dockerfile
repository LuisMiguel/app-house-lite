# Imagen multi-stage del backend app-house (HIST-002).
# Requiere BuildKit (Docker Compose v2 lo usa por defecto) por los cache mounts de Maven.
# Tags y digests copiados literalmente de docs/evidence/E0-HIST-002.md; no se usa `latest`
# ni etiquetas de familia. El endurecimiento de paquetes Alpine se aplica en la etapa runtime
# (ADR-004); el criterio OSV duro se verifica sobre la imagen runtime endurecida (E0-bis) y
# sobre la imagen final (E1).

# --- Etapa de build ---------------------------------------------------------
FROM maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320 AS build

WORKDIR /build

# Dependencias primero para maximizar el reuso de capas; la caché de Maven vive en /root/.m2.
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -DskipTests dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -DskipTests package

# --- Etapa de runtime -------------------------------------------------------
FROM eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474 AS runtime

# Endurecimiento: parches publicados de Alpine 3.24 (E0: 31 avisos corregibles), limpieza
# del índice de apk y directorio del volumen persistente de adjuntos (HIST-022) propiedad
# del uid 10001 para que el volumen nombrado herede ese propietario (compatible read_only).
# Se ejecuta al construir la imagen, nunca al arrancar el contenedor.
RUN apk upgrade --no-cache \
 && rm -rf /var/cache/apk/* \
 && addgroup -S -g 10001 app \
 && adduser -S -u 10001 -G app -h /app -s /sbin/nologin app \
 && mkdir -p /data/attachments \
 && chown 10001:10001 /data/attachments

WORKDIR /app

# Solo el jar ejecutable; ni Maven, ni JDK, ni código fuente, ni caché de dependencias.
COPY --from=build --chown=10001:10001 /build/target/app-house-backend-*.jar /app/app.jar

USER 10001:10001

EXPOSE 8080

# El health check se declara una sola vez en docker-compose.yml (evita definiciones divergentes).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
