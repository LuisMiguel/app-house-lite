# Testing Standard

Complementa FRAMEWORK.md; `verify` comprueba su cumplimiento y `dev` lo aplica desde el principio.

**Obligatorio**
- Backend: JUnit 5 + Mockito. Frontend: framework de pruebas del proyecto.
- Cobertura ≥ 80 % sobre código nuevo o modificado (FRAMEWORK, gate 3).
- Probar casos felices, erróneos y límite.
- Todo bug corregido incluye un test de regresión.
- Pruebas automatizables y deterministas.

**Recomendado:** tests de integración (Testcontainers sobre el daemon `dind`), Playwright en frontend, contract testing en APIs.

**Prohibido:** tests no deterministas, dependencias de servicios externos reales (Testcontainers sobre `dind` está permitido), cobertura artificial o tests sin valor funcional.
