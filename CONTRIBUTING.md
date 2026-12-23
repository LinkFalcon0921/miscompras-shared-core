# Guía de Contribución y Reglas de Commits

## 1. Estrategia de Ramas

El repositorio sigue un flujo estricto basado en Pull Requests:

- `master`: Producción (protegida, solo merges desde `staging` aprobados por el Auditor Humano).
- `staging`: Beta / pre-producción (solo merges desde `develop`).
- `develop`: Integración continua (recibe PRs desde ramas de trabajo).
- Ramas de trabajo (creadas desde `develop`):
  - `feature/<nombre-corto>` — Nuevas funcionalidades, modelos, contratos o reglas de dominio.
  - `fix/<nombre-corto>` — Corrección de errores.
  - `docs/<nombre-corto>` — Cambios de documentación.
  - `chore/<nombre-corto>` — Mantenimiento, CI/CD o configuración.

> **Regla:** Prohibido hacer commits directos a `master`, `staging` o `develop`.

---

## 2. Regla de Commits (Conventional Commits)

Todos los commits deben seguir el formato:

```text
<tipo>(<ámbito opcional>): <descripción breve en imperativo>
```

### Tipos permitidos
- `feat`: Nueva funcionalidad o entidad/contrato/regla.
- `fix`: Corrección de un bug.
- `docs`: Cambios en documentación (`README.md`, `GEMINI.md`, `docs/`).
- `test`: Adición o corrección de pruebas.
- `refactor`: Refactorización sin cambio de comportamiento.
- `ci`: Cambios en GitHub Actions o scripts de CI.
- `chore`: Tareas de mantenimiento, dependencias o build.

### Ejemplos
- `feat(shared-models): add EncryptedEnvelope and RoomState`
- `fix(shared-domain): enforce delete-wins cooldown window`
- `docs(github): add PR template and commit guidelines`
