# HIST-002: Despliegue del backend

Prioridad: Media. Dependencias: HIST-001 aprobado.

## Descripción
Dotar al backend de app-house de despliegue reproducible y observable con Docker.

## Alcance
Incluido: Dockerfile del backend (multi-stage, usuario no root, versiones fijadas), docker-compose.yml
con health checks sobre Actuator, política de reinicio, variables por entorno, .dockerignore y .env.example.
Excluido: CI/CD, base de datos, Redis.

## Criterios de aceptación
1. `docker compose build` y `docker compose up` dejan el backend en estado healthy.
2. Ningún secreto en imágenes, Compose ni scripts.
3. Versiones de imagen fijadas (sin `latest`).
4. Estrategia de recuperación documentada (política de reinicio, volúmenes si los hubiera).
5. Tiempo de build, tiempo de despliegue y tamaño de imagen medidos y registrados.
