# Imagen multi-stage del frontend app-house (HIST-034).
# Tags y digests fijados desde el daemon dind (Docker Hub, amd64) con
# `docker manifest inspect`; nunca `latest` (ADR-004).
# - Etapa build: Node 22.24.0 Alpine; compila Angular en modo producción.
# - Etapa runtime: Nginx unprivileged 1.30.9 Alpine; usuario 101:101 y puerto 8080.

FROM node:22.24.0-alpine@sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975 AS build

WORKDIR /build

# Dependencias primero para maximizar el reuso de capas.
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build:prod

FROM nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8 AS runtime

# Endurecimiento: parches publicados de Alpine 3.24 (busybox, zlib...) y
# limpieza del índice de apk (ADR-004; mismo patrón que el backend).
USER root
RUN apk upgrade --no-cache \
 && rm -rf /var/cache/apk/*

# Configuración Nginx (SPA, proxy same-origin, cabeceras, caché, límites).
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY nginx/security-headers.conf /etc/nginx/snippets/security-headers.conf

# Build de producción de Angular; propietario 101:101 (usuario de la imagen).
COPY --from=build --chown=101:101 /build/dist/app-house-lite-frontend/browser /usr/share/nginx/html

USER 101:101

EXPOSE 8080

# El health check se declara en docker-compose.yml (wget a /healthz).
