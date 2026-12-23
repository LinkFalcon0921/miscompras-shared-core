# Estrategia Agéntica, Modularidad y Pipeline CI/CD (`AGENTIC_CICD.md`)

## 1. Modelo de Operación Agéntica

El desarrollo, pruebas e integración se ejecutan de forma **agéntica** bajo supervisión de un **Auditor Humano**. Los agentes siguen estrictamente la jerarquía: `ARCHITECTURE.md` → `API_SPEC.md` → `DATA_SCHEMA.md` → `SHARED_CORE_SPEC.md` → `ANTIGRAVITY_SHARED_CORE_SPEC.md`.

---

## 2. Topología de 3 Repositorios Modulares

```mermaid
flowchart TB
    subgraph RepoShared["Repo 1: RepoSharedCore (Librería KMP Pura)"]
        S_Models[":shared-models"]
        S_Contracts[":shared-contracts"]
        S_Domain[":shared-domain"]
        S_Contracts --> S_Models
        S_Domain --> S_Models
        S_Domain --> S_Contracts
    end

    subgraph RepoBackend["Repo 2: RepoBackend (JVM / Ktor)"]
        B_Core[":core-domain"]
        B_Ports[":ports"]
        B_Adapters[":adapters"]
        B_App[":server-app"]
        B_App --> B_Core
        B_App --> B_Adapters
        B_Adapters --> B_Ports
    end

    subgraph RepoMobile["Repo 3: RepoMobile (KMP / Android)"]
        M_Core[":core"]
        M_DB[":database (Room/KV)"]
        M_Notif[":notifications (Push/Inline/TTS)"]
        M_UI[":ui"]
        M_App[":app"]
        M_App --> M_UI
        M_App --> M_Core
        M_App --> M_DB
        M_App --> M_Notif
    end

    RepoShared -.->|"GitHub Packages (v*.*.*)"| RepoBackend
    RepoShared -.->|"GitHub Packages (v*.*.*)"| RepoMobile
```

* **Orden obligatorio de construcción:** `RepoSharedCore` → `RepoBackend` → `RepoMobile`.
* **Publicación Gradle:** `RepoSharedCore` publica automáticamente hacia **GitHub Packages** al crear un tag SemVer (`v*.*.*`) mediante GitHub Actions, sin servidor Maven propio.
* **Alcance de Plataforma (v1.0–v1.2):** Solo **JVM y Android en Linux**. Ningún workflow ejecuta macOS/iOS.

---

## 3. Estrategia de Ramas y Gobernanza (PR-Only)

* Ramas de trabajo: cualquier rama distinta de `develop`, `staging` y `master` (ej. `feature/*`, `fix/*`, `docs/*`, `chore/*`) creada desde `develop`. `auto-pr-to-develop.yml` abre el PR hacia `develop` automáticamente tras cada `push`.
* Ramas protegidas: `develop` (integración, merge **Squash**), `staging` (beta de 4 usuarios, merge **Merge commit**) y `master` (producción, merge **Merge commit**). `promote-to-staging.yml` y `promote-to-master.yml` abren los PRs de promoción automáticamente.
* **Cero Desecho y ahorro de minutos:** Prohibidos los *commits* directos a ramas protegidas; `validate-branch-flow` se exige en todos los PRs y `build-and-test` (`./gradlew ktlintCheck check koverVerify`) corre únicamente cuando la base es `develop` (sin repetir builds en `staging`/`master`). Publicación SemVer (`v*.*.*`) exclusiva desde `master` vía `.github/workflows/publish.yml`.

---

## 4. Quality Gates Obligatorios (Ejecutores Linux)

1. **Análisis Estático y Seguridad:** Formato, detección de secretos y verificación de cero texto plano/montos en logs o push.
2. **Pruebas Unitarias y de Dominio Obligatorias:**
   * Transiciones válidas e inválidas de `RoomState` (incluyendo `CHECKOUT`) y `CardState` (incluyendo `AWAITING_DECISION`).
   * Motor *Delete-Wins* en `ConflictResolver` y reconciliación offline diferencial.
   * Buffer de edición de 1 hora, ventana de gracia de 2 horas y expiración exacta de membresía `EPHEMERAL`.
   * Truncado inteligente de notas (200/250 chars) y detección local de duplicados.
   * **`SettlementCalculator`:** `splitEvenly` con residuo exacto en `Long` centavos, validación de `Reparto cuadrado` y `computeSettlementBalance`.
   * **Permisos (`AuthorizationPolicy`):** `DeleteRoom` exclusivo de `OWNER`; edición de reparto y pagos para `OWNER`/`ADMIN`.
3. **Pruebas de Contrato:** Serialización/deserialización polimórfica de todos los subtipos de `RoomStreamEvent` y `DomainError`.
4. **Compilación Limpia:** `./gradlew check` en `RepoSharedCore`, contenedor OCI en `RepoBackend` y artefacto Android en `RepoMobile`.