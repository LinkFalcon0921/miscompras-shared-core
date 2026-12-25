# GEMINI.md — `miscompras-shared-core`

> Guía rápida de contexto, reglas innegociables e índice de lectura hacia la documentación del repositorio como única fuente de verdad.

---

## 1. Identidad y Propósito del Proyecto

`miscompras-shared-core` (`com.miscompras.core`) es la librería compartida **Kotlin Multiplatform (KMP)** pura que actúa como la única fuente de verdad en código para el ecosistema **Mis Compras**.

- **Consumidores:** Cliente móvil (`RepoMobile`, KMP/Android) y Backend (`RepoBackend`, Ktor/JVM), vía Gradle / **GitHub Packages**.
- **Módulos puros (3):**
  - `:shared-models` — Entidades inmutables, enums, `EncryptedEnvelope`, `MediaRef`, payloads descifrados y DTOs operativos.
  - `:shared-contracts` — Pares `Request`/`Response` serializables, eventos SSE (`RoomStreamEvent`) y errores estandarizados (`DomainError`).
  - `:shared-domain` — Lógica de negocio pura y determinista (máquinas de estado, `ConflictResolver`, políticas de ciclo de vida, `SettlementCalculator`, `AuthorizationPolicy`).

---

## 2. Stack y Restricciones Técnicas

- **Stack:** Kotlin `2.5.0` (JVM-only), Java (JDK) `21`, Gradle `9.8.1`, `kotlinx-serialization-json` `1.13.0`, Kotest `6.2.7`, MockK `1.14.13`, Kover `0.9.11`, ktlint `15.0.1`, GitHub Actions.
- **Restricción estricta de pureza:** Prohibido importar SDKs de Android, iOS UIKit, Ktor (Server/Client), motores de base de datos (Room, SQLite, PostgreSQL, Firebase), `java.time.*`, `BigDecimal`, `expect`/`actual`, librerías de red o frameworks de UI dentro de `:shared-models`, `:shared-contracts` y `:shared-domain`.

---

## 3. Mapa de Documentación

Consulta estos documentos antes de programar según la pregunta que necesites resolver:

| Documento | Qué pregunta responde | Cuándo consultarlo |
| :--- | :--- | :--- |
| [README.md](./README.md) | ¿Cómo se compila, publica localmente (`mavenLocal`) y consume el paquete vía GitHub Packages? | Al configurar el entorno, dependencias o publicación. |
| [docs/dise_o_de_arquitectura_del_sistema.md](./docs/dise_o_de_arquitectura_del_sistema.md) | ¿Cuáles son las fronteras E2EE, roles (`OWNER`/`ADMIN`/`MEMBER`/`EPHEMERAL_GUEST`, `BUYER`/`CONSULTANT`), membresías, multimedia y flujo de `CHECKOUT`? | Antes de diseñar o modificar reglas de seguridad, roles, medios o caja. |
| [docs/especificaci_n_agn_stica_de_api_y_eventos.md](./docs/especificaci_n_agn_stica_de_api_y_eventos.md) | ¿Cómo funcionan las máquinas de estado (`RoomState`, `CardState`), comandos, `RoomStreamEvent` y `EncryptedEnvelope`? | Antes de tocar contratos en `:shared-contracts` o transiciones de estado. |
| [docs/esquema_de_persistencia_abstracto_y_flujo_de_datos.md](./docs/esquema_de_persistencia_abstracto_y_flujo_de_datos.md) | ¿Qué entidades, campos cifrados vs. metadatos operativos y flujo de escritura/caché existen? | Antes de alinear DTOs, snapshots, `Timeline` o metadatos de persistencia. |
| [docs/estrategia_ag_ntica_modularidad_y_pipeline_ci_cd.md](./docs/estrategia_ag_ntica_modularidad_y_pipeline_ci_cd.md) | ¿Cuál es la topología de los 3 repositorios, la estrategia de ramas y los *Quality Gates* en Linux? | Antes de preparar PRs, pruebas obligatorias o cambios de CI/CD. |

---

## 4. Invariantes Innegociables

1. **Zero-Knowledge E2EE:** Prohibido manejar o registrar texto plano de salas, tarjetas, montos de liquidación, notas o imágenes en el servidor, logs o pasarelas push; todo contenido privado viaja en `EncryptedEnvelope` con `keyVersion`.
2. **Enlaces de invitación stateless:** La llave de sala viaja en el fragmento `#` de la URL (RFC 3986) y nunca se envía al servidor.
3. **Notas y validación de tamaño:** Límite de 200 caracteres con recorte semántico hasta 250 en cliente; validación estricta por `byteLength` en servidor.
4. **Precedencia `Delete-Wins`:** Resolución de conflictos con cooldown de restauración de 1–2 s (`CONFLICT_DELETE_WINS`, `RESTORE_COOLDOWN_ACTIVE`).
5. **Reconciliación offline diferencial e idempotencia:** Reconciliación desde `base_sequence_number` (sin sobrescritura ciega) e `idempotency_key` (UUID v4) obligatorio en toda mutación.
6. **Estados vigentes, membresías y dinero:**
   - Sala (`RoomState`): `PENDING`, `ACTIVE`, `CHECKOUT`, `CLOSED`, `ARCHIVED`.
   - Ciclo de vida bifurcado (`RoomLifecycleMode`): `EPHEMERAL_TTL` cerrada = registro histórico inmutable (`isImmutableRecord`, `ROOM_IMMUTABLE_RECORD`); sesión común (`MANUAL_CLOSE`, `PERMANENT`, `RECURRENT`) = borrado lógico (*tombstone*) solo por `OWNER` preservando estado de pago.
   - Duraciones de invitación (`InviteDurationPreset`): `@JvmRecord data class` que aloja `kotlin.time.Duration` (no `enum class`).
   - Tarjeta (`CardState`): `PENDING`, `AWAITING_DECISION`, `COMPLETED`, `REJECTED`, `ALTERNATIVE_PROPOSED`, `DELETED`.
   - Membresías: `PERMANENT` vs `EPHEMERAL`.
   - Montos de liquidación: siempre en unidades mínimas enteras (`Long`, nunca `Float` ni `Double`).
7. **Auditoría en `Timeline`:** Toda mutación de estado exige su entrada correspondiente en `Timeline`.

---

## 5. Flujo de Trabajo y Gobernanza

- **Ramas y commits:** `<rama-trabajo>` (cualquier rama distinta de `develop`/`staging`/`master`) → `develop` (merge **Squash**) → `staging` (merge **Merge commit**) → `master` (merge **Merge commit**), siempre mediante Pull Request; nunca hacer commits directos a ramas protegidas. Usa **Conventional Commits** (`feat:`, `fix:`, `refactor:`, `docs:`, `test:`, `chore:`, `ci:`) para mantener limpios los resúmenes de PR, [CHANGELOG.md](./CHANGELOG.md) y GitHub Releases.
- **Automatización de PRs:** `auto-pr-to-develop.yml`, `promote-to-staging.yml` y `promote-to-master.yml` crean y actualizan automáticamente la descripción de los PRs mediante `.github/scripts/generate-pr-body.sh` usando `PROMOTION_TOKEN` (con fallback a `GITHUB_TOKEN`).
- **Checklist de release:** antes de promover a `master`, actualizar [CHANGELOG.md](./CHANGELOG.md) moviendo `[Unreleased]` a `[X.Y.Z]` y luego dejar que `auto-tag-on-merge.yml` cree (o empujar manualmente) el tag `vX.Y.Z` desde `master`.
- **Auditoría humana:** El usuario humano actúa como auditor/orquestador y aprueba los merges finales.
- **Pruebas y CI:** Cada tarea debe incluir pruebas automatizadas (unitarias y de contrato contra `API_SPEC.md`) ejecutables en Linux (`./gradlew ktlintCheck check koverVerify`; `check` incluye `checkKotlinAbi`). En `ci.yml`, `validate-branch-flow` corre en todos los PRs, y `validate-version-bump` + `build-and-test` corren únicamente cuando la base es `develop`. Versión inicial `0.1.0` publicada en GitHub Packages + GitHub Releases vía tags `v*.*.*` desde `master` (`.github/workflows/publish.yml`). Sin CI de iOS en v1.0–v1.2.

### Regla Obligatoria de Versionado (`MAJOR.MINOR.HOTFIX`)

> [!IMPORTANT]
> **Regla obligatoria para todo agente de IA y colaborador:** cada cambio de código aplicado a `:shared-models`, `:shared-contracts`, `:shared-domain` o `buildSrc` **DEBE** incrementar `version` en [gradle.properties](./gradle.properties) (formato estricto `MAJOR.MINOR.HOTFIX`) y documentar el cambio en [CHANGELOG.md](./CHANGELOG.md) dentro del **mismo commit/PR**.

- **`MAJOR` (`X.0.0`):** cambio incompatible en API/ABI, contratos o frontera E2EE.
- **`MINOR` (`x.Y.0`):** nueva funcionalidad retrocompatible.
- **`HOTFIX` (`x.y.Z`):** corrección de errores, parches internos o ajustes sin cambio de contrato público.

Ningún PR con cambios de código podrá aprobarse ni mergearse si `version` en [gradle.properties](./gradle.properties) no supera numéricamente la versión de la rama base (`develop`) y del último tag publicado.

---

## 6. Estándar SOLID y Contratos de Dominio

- **Separación de capas:** `:shared-models` (datos puros) ← `:shared-contracts` (contratos wire + interfaces de dominio en `com.miscompras.core.contracts.domain`) ← `:shared-domain` (implementaciones concretas `class Default<Nombre>`).
- Toda lógica de negocio, política, máquina de estado, validador, reconciliador o calculador DEBE definirse como `interface` pública en `:shared-contracts` (`com.miscompras.core.contracts.domain`) + implementación concreta `class Default<Nombre>` en `:shared-domain` con inyección de dependencias por constructor.
- Prohibido usar `object` singletons para servicios o reglas de negocio (los `object` se reservan exclusivamente para constantes `const val` puras como `ApiHeaders`/`ApiLimits`/`ApiRoutes` y ramas `data object` dentro de un `sealed interface`).
- Toda decisión, resultado de validación, transición de estado o resultado de reconciliación con múltiples salidas DEBE modelarse como `sealed interface` exhaustivo.
- Las colaboraciones entre componentes de dominio (ej. `DefaultOfflineReconciler` usando `RoomStateMachine`, `CardStateMachine`, `AccessPolicy`) deben recibir los contratos (`interface`) por constructor, nunca invocar implementaciones concretas globales.
- Los DTOs, Value Objects, Payloads y Enums de `:shared-models` y `:shared-contracts` permanecen como `data class` / `@JvmRecord` / `enum class` inmutables.

---

## 7. Regla "Shared-Core First" y Frontera de Módulos (Guardrail de Core)

Espejo normativo de la regla **"Shared-Core First" por Versión** adoptada en `miscompras-backend-srv` para preparar la Fase 3 (REST + SSE) y la integración con Mobile (KMP):

1. **Responsabilidad estricta por módulo:**
   - **`:shared-models` (`com.miscompras.core.models`):** entidades/modelos de dominio compartidos, value objects y enums portables KMP (`@Serializable`, exclusivamente `String`, `Long` `*_epoch_ms`, `Int`, `Boolean` y colecciones estándar; prohibido `java.util.*`, `java.time.*`, Ktor, Exposed, JDBC o `java-jwt`).
   - **`:shared-contracts` (`com.miscompras.core.contracts`, `com.miscompras.core.contracts.domain`):** todos los DTOs de red nuevos (`*Request`, `*Response`, `*Dto`), envelopes/payloads de eventos SSE (`RoomEventEnvelope`/`RoomEvent`), paginación por secuencia (`SequencePageRequest`/`SequencePageResult`), `ApiErrorCode`, constantes de protocolo (`ApiHeaders`, `ApiLimits`, `ApiRoutes`) e interfaces puras de dominio.
   - **`:shared-domain` (`com.miscompras.core.domain`):** políticas puras de validación, máquinas de estado y ciclo de vida consumibles tanto por Backend como por Mobile (sin I/O ni relojes de plataforma).
2. **Rechazo explícito de contaminación de servidor o cliente:**
   - Prohibido aceptar en Core puertos de infraestructura (`*Repository`, `*Service`, `TransactionRunner`, `CachePort`, `TokenService`), configuraciones de servidor (`AppConfig`, `JwtConfig`), secretos o campos internos (`tokenHash`, `jti`, `SQLException`), respuestas operativas internas (`/health/*`) o dependencias de UI móvil.
3. **Política de versionado y compatibilidad:**
   - **`MINOR`** al añadir contratos públicos nuevos retrocompatibles; **`HOTFIX`** para correcciones, documentación normativa o ajustes internos sin expandir la API pública.
   - En **`0.x`**: ajustes limpios documentados explícitamente en [CHANGELOG.md](./CHANGELOG.md). A partir de **`1.0.0`**: únicamente cambios aditivos + `@Deprecated` durante ventana de transición, o incremento **`MAJOR`**.
   - **Publicación obligatoria:** toda nueva versión de `miscompras-shared-core` debe publicarse en GitHub Packages antes de que Backend o Mobile promuevan PRs que la consuman.

---

## 8. Protocolo Antes de Editar

1. Leer los documentos enlazados que apliquen a la tarea.
2. Si un cambio altera modelos, contratos o reglas compartidas, proponer primero el cambio en la especificación correspondiente y señalar su impacto en Mobile y Backend.
3. Usar nombres claros en inglés para código, DTOs y enums (alineados a la spec) y responder explicaciones y PRs en español.
