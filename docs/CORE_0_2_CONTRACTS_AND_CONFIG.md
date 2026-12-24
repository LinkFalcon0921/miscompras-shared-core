# Contratos y Configuración de `miscompras-shared-core` (Serie `0.2.x`)

Este documento explica en lenguaje claro la función de los contratos introducidos en la serie **`0.2.x`**, su relación con el **Anillo 0** y el **Anillo 2** de `miscompras-backend-srv`, y cómo deben configurarse en consumidores reales (Backend y Mobile) sin acoplarse a constantes fijas.

---

## 1. Filosofía de Configuración (Sin Hardcoding Rígido)

`miscompras-shared-core` es una librería pura (sin I/O, sin lectura de disco ni `System.getenv`). Por ello:

1. **Prioridad 1 — Archivo `.properties` del consumidor:** en servicios y apps, los valores operativos (algoritmos de cifrado permitidos, versión mínima de clave, tamaño máximo de sobres y blobs multimedia, tamaño de página) deben leerse desde un archivo `.properties`.
2. **Prioridad 2 — `.env` o variables de entorno del sistema:** si el archivo `.properties` no existe o no define una clave, el consumidor debe leerla desde `.env` o las variables de entorno del sistema operativo.
3. **Prioridad 3 — Defaults del Core (`ApiLimits` / `DefaultEncryptionAlgorithms`):** los valores constantes definidos en `miscompras-shared-core` existen **únicamente como respaldo interno o para pruebas unitarias rápidas**, nunca como única configuración fija de producción.

### Claves recomendadas para `.properties` y variables de entorno

| Propiedad `.properties` | Variable de entorno | Valor fallback en Core | Propósito |
| :--- | :--- | :--- | :--- |
| `e2ee.minKeyVersion` | `E2EE_MIN_KEY_VERSION` | `1` (`ApiLimits.MIN_KEY_VERSION`) | Versión mínima aceptada de clave de sala (`keyVersion`). |
| `e2ee.maxSchemaVersion` | `E2EE_MAX_SCHEMA_VERSION` | `1` (`ApiLimits.CURRENT_ENVELOPE_SCHEMA_VERSION`) | Versión máxima soportada del formato de `EncryptedEnvelope`. |
| `e2ee.allowedAlgorithms` | `E2EE_ALLOWED_ALGORITHMS` | `AEAD_V1,AES_256_GCM,XCHACHA20_POLY1305` | Lista blanca (allow-list) de algoritmos AEAD aceptados. |
| `e2ee.maxPayloadBytes` | `E2EE_MAX_PAYLOAD_BYTES` | `16384` (`ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES`) | Tamaño máximo en bytes de un sobre cifrado JSON. |
| `media.maxBlobBytes` | `MEDIA_MAX_BLOB_BYTES` | `10485760` (`ApiLimits.DEFAULT_MAX_MEDIA_BLOB_BYTES`, 10 MiB) | Tamaño máximo en bytes de un blob multimedia cifrado (en `Long`). |
| `timeline.defaultPageSize` | `TIMELINE_DEFAULT_PAGE_SIZE` | `50` (`ApiLimits.DEFAULT_TIMELINE_PAGE_SIZE`) | Tamaño por defecto de página en consultas por cursor. |
| `timeline.maxPageSize` | `TIMELINE_MAX_PAGE_SIZE` | `200` (`ApiLimits.MAX_TIMELINE_PAGE_SIZE`) | Límite superior permitido por página en consultas por cursor. |
| `sync.maxOfflineBatch` | `SYNC_MAX_OFFLINE_BATCH` | `100` (`ApiLimits.MAX_OFFLINE_MUTATIONS_BATCH`) | Cantidad máxima de mutaciones offline por lote de reconciliación. |

---

## 2. Mapa de Versiones `0.2.x` y Alineación con Anillos del Backend

### Versión `0.2.1` — Errores de Frontera y Límites Base (`:shared-contracts`)
- **Anillo 0 (`AppError`, `StatusPages`, `ValidationResult`):**
  - Se añaden 6 códigos transversales a `ApiErrorCode`: `INVALID_PAYLOAD`, `VALIDATION_ERROR`, `FORBIDDEN`, `RATE_LIMIT_EXCEEDED`, `INVALID_ENCRYPTED_ENVELOPE` y `SERVICE_UNAVAILABLE`.
  - Se añaden constantes de respaldo a `ApiLimits`, incluyendo `DEFAULT_MAX_MEDIA_BLOB_BYTES` en `Long` para evitar desbordamientos al validar archivos masivos (ej. `1 GiB+`).

### Versión `0.2.2` — Frontera E2EE Configurable (`:shared-models`, `:shared-contracts`, `:shared-domain`)
- **Anillo 0 (`EnvelopePolicyValidator`, `ZeroKnowledgeGuard`, `SharedCoreModule`):**
  - `EncryptedEnvelope` añade `schemaVersion` y `aad` opcional (retrocompatible con `0.1.1`).
  - `EnvelopePolicyConfig` encapsula todos los límites y algoritmos permitidos inyectables por constructor desde `.properties` / env.
  - `EnvelopeValidator` / `DefaultEnvelopeValidator` valida la estructura externa del sobre y el tamaño de blobs multimedia sin descifrar contenido (Zero-Knowledge).

### Versión `0.2.3` — Paginación por Cursor (`:shared-contracts`)
- **Anillo 2 (`TimelineRepository`, `RoomRepository`, `CardRepository`):**
  - `SequencePageRequest` y `SequencePageResult<T>` estandarizan las consultas paginadas por `sequenceNumber` con validación de límites superior e inferior.
