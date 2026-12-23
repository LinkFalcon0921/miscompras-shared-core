# GEMINI.md — `miscompras-shared-core`

## 1. Propósito y Contexto

`miscompras-shared-core` es una librería **Kotlin Multiplatform (KMP)** pura que actúa como la **única fuente de verdad en código** (modelos, contratos API/SSE y lógica de dominio determinista) para el ecosistema **Mis Compras**.

Es consumida por:
- **Backend (`RepoBackend`):** Ktor / JVM.
- **Cliente Móvil (`RepoMobile`):** Android / KMP.

### Principios Rectores
- **Independencia de Infraestructura:** Ningún módulo puede importar Android SDK, iOS UIKit, Ktor Server/Client, Room, SQLite, PostgreSQL ni Firebase.
- **Zero-Knowledge (E2EE) en contenido / State-Aware en flujo:** Todo contenido sensible (títulos, notas, montos en centavos, métodos de pago, referencias multimedia) viaja opaco dentro de `EncryptedEnvelope`. El servidor solo ve metadatos operativos (`room_id`, `card_id`, `actor_id`, roles, estados, `sequence_number`, `timestamp_utc`).
- **Offline-First:** La divergencia se resuelve en el servidor mediante reconciliación diferencial y precedencia *Delete-Wins*.

---

## 2. Arquitectura Modular

| Módulo | Responsabilidad | Dependencias |
| :--- | :--- | :--- |
| `:shared-models` | Estructuras de datos inmutables, enums (`RoomState`, `CardState`, `MediaKind`, roles, membresías), `EncryptedEnvelope`, `MediaRef`, payloads descifrados (`CardContent`, `RoomSettlementContent`) y DTOs operativos (`RoomSummaryDto`, `RoomMemberDto`, `TimelineEventDto`). | Ninguna interna |
| `:shared-contracts` | Pares `Request`/`Response` serializables, unión sellada de eventos SSE (`RoomStreamEvent` con discriminador `"event_type"`) y errores estandarizados (`DomainError`). | `:shared-models` |
| `:shared-domain` | Lógica de negocio pura y determinista: `StateTransitionValidator`, `ConflictResolver` (*Delete-Wins*), `RoomLifecyclePolicy` (buffer 1h, gracia 2h, expiración efímera), `CooldownEvaluator`, `CardTextProcessor` (recorte 200/250 chars y duplicados), `SettlementCalculator` (`Long` centavos, `splitEvenly`) y `AuthorizationPolicy`. | `:shared-models`, `:shared-contracts` |

---

## 3. Convenciones Técnicas y Contratos

- **Stack:** Kotlin `2.5.x` (Multiplatform), JDK `21`, `kotlinx.serialization` (JSON).
- **Serialización:** Propiedades Kotlin en `camelCase`; wire JSON en `snake_case` mediante `@SerialName`.
- **Dinero:** Exacto en `Long` (unidad mínima / centavos). Prohibido usar `Float` o `Double`.
- **Tiempo:** ISO-8601 UTC (`YYYY-MM-DDTHH:MM:SS.sssZ`).
- **Idempotencia:** Toda mutación requiere `Idempotency-Key` (UUID v4).
- **Cifrado (`EncryptedEnvelope`):** Incluye `key_version`, `algorithm` (`AEAD_V1`), `nonce`, `ciphertext`, `byte_length`.

### Reglas de Dominio Críticas
- **Permisos (`RoomPermissionRole`):** `OWNER` (único que puede ejecutar `DeleteRoom`), `ADMIN` (puede editar reparto y marcar pagos), `MEMBER`, `EPHEMERAL_GUEST`.
- **Rol Operativo en Vivo (`LiveOperationalRole`):** `BUYER` | `CONSULTANT`.
- **Membresías:** `PERMANENT` vs `EPHEMERAL` (con `access_expires_at`).
- **Estados de Sala (`RoomState`):** `PENDING`, `ACTIVE`, `CHECKOUT`, `GRACE_PERIOD`, `CLOSED`, `ARCHIVED`.
- **Estados de Tarjeta (`CardState`):** `PENDING`, `AWAITING_DECISION`, `COMPLETED`, `REJECTED`, `ALTERNATIVE_PROPOSED`, `DELETED`.

---

## 4. Comandos y CI/CD

- **Plataforma objetivo (v1.0–v1.2):** JVM y Android en ejecutores **Linux** (sin pipelines macOS).
- **Compilar y probar:** `./gradlew check`
- **Pruebas de dominio:** `./gradlew :shared-domain:jvmTest`
- **Publicar localmente:** `./gradlew publishToMavenLocal`
- **Publicación remota:** GitHub Packages al crear un tag SemVer (`v*.*.*`).

---

## 5. Documentación de Referencia

- [README.md](./README.md) — Resumen del proyecto, instalación local y consumo remoto.
- [docs/dise_o_de_arquitectura_del_sistema.md](./docs/dise_o_de_arquitectura_del_sistema.md) — Topología, seguridad E2EE, roles, multimedia y flujo de caja.
- [docs/especificaci_n_agn_stica_de_api_y_eventos.md](./docs/especificaci_n_agn_stica_de_api_y_eventos.md) — Máquinas de estado, catálogo de comandos y eventos SSE.
- [docs/esquema_de_persistencia_abstracto_y_flujo_de_datos.md](./docs/esquema_de_persistencia_abstracto_y_flujo_de_datos.md) — Modelo entidad-relación y flujo de escritura/caché.
- [docs/estrategia_ag_ntica_modularidad_y_pipeline_ci_cd.md](./docs/estrategia_ag_ntica_modularidad_y_pipeline_ci_cd.md) — Topología de 3 repositorios, ramas y *Quality Gates*.
