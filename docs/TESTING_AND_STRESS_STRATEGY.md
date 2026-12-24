# Estrategia de Pruebas Exigentes y Límites Agresivos (`0.2.x`)

Este documento define **cómo deben probarse** los contratos y validadores de `miscompras-shared-core` más allá de comprobaciones triviales (`A == B`). Sirve como guía obligatoria para desarrolladores y futuros agentes especializados en QA/pruebas.

---

## 1. Principios de Pruebas

1. **Probar fronteras reales, no solo caminos felices:** cada límite numérico debe probarse en `min - 1`, `min`, `max`, `max + 1` y valores extremos (`0`, negativos, `Int.MAX_VALUE`, `Long.MAX_VALUE`).
2. **Probar cargas agresivas sin comprometer el sistema:** verificar que archivos de **1 GiB (`1_073_741_824L` bytes)**, **10 GiB** o `Long.MAX_VALUE` sean rechazados instantáneamente en validación de metadatos (`byteLength`) **antes** de reservar memoria o escribir en almacenamiento.
3. **Probar configuración dinámica (no solo defaults):** inyectar políticas personalizadas (`EnvelopePolicyConfig`) con límites más estrictos (sistemas pequeños pero productivos, ej. 2 KiB de sobre / 1 MiB de media / un solo algoritmo AEAD permitido) y verificar que el validador obedezca exactamente la configuración inyectada.
4. **Probar masificación y abuso de lotes:** verificar rechazos ante solicitudes de paginación masivas (ej. `limit = 100_000` o `Int.MAX_VALUE`) y secuencias negativas.

---

## 2. Matriz de Escenarios Exigentes por Componente

| Componente | Escenario agresivo / borde | Resultado esperado |
| :--- | :--- | :--- |
| `ApiErrorCode` (`0.2.1`) | Serialización/deserialización de todos los códigos nuevos dentro de `ApiErrorResponse` con `details` vacíos y poblados. | Round-trip exacto sin pérdida ni claves desconocidas. |
| `EnvelopePolicyConfig` (`0.2.2`) | Construcción con `allowedAlgorithms` vacío, `maxPayloadBytes <= 0`, `maxMediaBlobBytes <= 0`, `minKeyVersion < 1`, `maxSupportedSchemaVersion < 1`. | `IllegalArgumentException` fail-fast al construir la configuración. |
| `DefaultEnvelopeValidator.validate` (`0.2.2`) | Sobre en el límite exacto (`byteLength == maxPayloadBytes`) vs `maxPayloadBytes + 1` vs `Int.MAX_VALUE` vs `0` vs `-1`. | Exacto: `Allowed`; `max + 1` y `Int.MAX_VALUE`: `Denied(PAYLOAD_BYTE_LIMIT_EXCEEDED)`; `<= 0`: `Denied(INVALID_ENCRYPTED_ENVELOPE)`. |
| `DefaultEnvelopeValidator.validate` (`0.2.2`) | Algoritmo no autorizado por política inyectada (ej. `AEAD_V1` rechazado cuando la política solo permite `XCHACHA20_POLY1305`), `nonce` o `ciphertext` en blanco o solo espacios, `keyVersion < minKeyVersion`, `schemaVersion > maxSupportedSchemaVersion`. | `Denied(INVALID_ENCRYPTED_ENVELOPE)`. |
| `DefaultEnvelopeValidator.validateMediaBlobSize` (`0.2.2`) | Archivo en límite exacto (`10 MiB`), `10 MiB + 1`, **1 GiB (`1_073_741_824L`)**, **100 GiB**, `Long.MAX_VALUE`, `0L`, `-1L`. | Exacto: `Allowed`; `> max`: `Denied(PAYLOAD_BYTE_LIMIT_EXCEEDED)`; `<= 0L`: `Denied(INVALID_ENCRYPTED_ENVELOPE)`. |
| `SequencePageRequest` (`0.2.3`) | `limit = 1`, `limit = max`, `limit = 0`, `limit = -10`, `limit = 100_000`, `afterSequence = 0L`, `afterSequence = -1L`, `afterSequence = Long.MAX_VALUE`. | Válidos aceptados; fuera de rango o negativos rechazados con `IllegalArgumentException`. |

---

## 3. Recomendaciones para Futuros Agentes de QA / Estrés

Cuando se implementen pruebas de carga o property-based testing extendido (`kotest-property`):
- Usar generadores `Arb.long(min = 1_073_741_824L, max = Long.MAX_VALUE)` para demostrar que **ningún** tamaño de blob de `1 GiB+` atraviesa `validateMediaBlobSize` bajo políticas de producción estándar.
- Usar generadores `Arb.int(min = maxPayloadBytes + 1, max = Int.MAX_VALUE)` para validar rechazo determinista de sobres gigantes.
- Simular entornos pequeños/productivos (ej. dispositivos con poca RAM o cuota reducida) inyectando `EnvelopePolicyConfig` con límites bajos (`maxPayloadBytes = 1024`, `maxMediaBlobBytes = 512_000L`) y validar que el comportamiento es 100% parametrizable.
