# Evidencia aportada por la persona — <ID>

<!-- Pega la salida CRUDA de los comandos. Los agentes la citan como aportada por ti y nunca la completan ni la estiman. -->

## E0 — antes de crear Dockerfile/Compose

Commit (`git rev-parse HEAD`):
Comandos que te indica el DESIGN (tags exactos, digests `sha256`, resultado OSV de la imagen de runtime):

```text
<salida>
```

## E1 — antes de verificar la operación

Commit (`git rev-parse HEAD`):
Build, arranque, health, tiempos y tamaños:

```text
<salida>
```

La evidencia solo vale si `git diff --stat <commit>..HEAD -- <ficheros de despliegue>` está vacío.
