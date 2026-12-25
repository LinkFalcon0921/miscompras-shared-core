# Changelog

All notable changes to `miscompras-shared-core` are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.5.0] - 2026-12-25

### Added
- **`:shared-contracts` (`com.miscompras.core.contracts`):**
  - Nuevas constantes de protocolo SSE en [ApiConstants.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/ApiConstants.kt): `ApiHeaders.LAST_EVENT_ID` (`"Last-Event-ID"`), `ApiQueryParams.AFTER_SEQUENCE` (`"afterSequence"`) y `SseEventNames` (`TIMELINE_EVENT`, `HEARTBEAT`, `RESYNC_REQUIRED`), reutilizando `ApiRoutes.ROOM_STREAM` (`"/v1/rooms/{roomId}/stream"`).
  - Nuevos contratos wire Zero-Knowledge en `RealtimeSseContracts.kt`: `RealtimeEventEnvelope`, `RealtimeHeartbeatPayload` y `RealtimeResyncRequiredPayload`, conviviendo sin ruptura con `RoomEventEnvelope` y `RoomEvent`.
- **Pruebas:** suite Kotest `RealtimeSseContractsTest` verificando round-trip JSON de los contratos SSE y constantes de protocolo.

## [0.4.0] - 2026-12-25

### Added
- **`:shared-contracts` (`com.miscompras.core.contracts`):**
  - Nuevo código `ApiErrorCode.IDEMPOTENCY_IN_PROGRESS` (petición concurrente con la misma `Idempotency-Key` aún en ejecución; respuesta HTTP `409 Conflict` con `Retry-After`), manteniendo intacto `ApiErrorCode.IDEMPOTENCY_CONFLICT`.
  - Nueva constante de cabecera `ApiHeaders.RETRY_AFTER` (`"Retry-After"`), manteniendo intacta `ApiHeaders.IDEMPOTENCY_KEY`.
- **Pruebas:** casos Kotest en `DomainSyncContractsTest` verificando la presencia y serialización JSON de `ApiErrorCode.IDEMPOTENCY_IN_PROGRESS` y la constante `ApiHeaders.RETRY_AFTER`.

## [0.3.1] - 2026-12-25

### Changed
- **Gobernanza (`GEMINI.md`):** formalizada la regla espejo **"Shared-Core First" y Frontera de Módulos (Guardrail de Core)** fijando la responsabilidad estricta entre `:shared-models`, `:shared-contracts` y `:shared-domain`, el rechazo explícito de contaminación de servidor/cliente y la política de versionado/compatibilidad (`0.x` vs `1.0.0+`) en preparación para Fase 3 (REST + SSE) e integración Mobile (KMP).
- **Auditoría de portabilidad (`0.3.0 → 0.3.1`):** verificada ausencia total de imports no portables (`java.util.*`, `java.time.*`, Ktor, Exposed, JDBC, `java-jwt`) en los tres módulos; sin cambios disruptivos de ABI respecto a `0.3.0`.

## [0.3.0] - 2026-12-25

### Added
- **`:shared-models` (`com.miscompras.core.models`):**
  - Nuevo enum `MemberStatus` (`ACTIVE`, `REMOVED`).
  - Nuevos DTOs compartidos `@Serializable`: `SettlementDto`, `RoomInviteSummaryDto` (Zero-Knowledge, sin `tokenHash`) y `ValidationViolation` (con invariantes no-vacíos).
  - Campo retrocompatible `version: Long = 1L` (`@SerialName("version")`) en `RoomSummaryDto` y `CardDto` para optimistic locking.
- **`:shared-contracts` (`com.miscompras.core.contracts`, `com.miscompras.core.contracts.domain`):**
  - Nuevos valores granulares en `ApiErrorCode`: `OPTIMISTIC_LOCK_CONFLICT`, `INVITE_EXPIRED`, `INVITE_REVOKED`, `INVITE_MAX_USES_REACHED`, `ALREADY_ROOM_MEMBER`, `SELF_SETTLEMENT_NOT_ALLOWED`, `CARD_IMMUTABLE_RECORD`, `SETTLEMENT_IMMUTABLE_RECORD`.
  - Nueva constante de cabecera `ApiHeaders.REQUEST_ID` (`"X-Request-Id"`).
  - Nuevos DTOs wire de settlements, invitaciones, optimistic locking y restore: `CreateSettlementRequest`, `UpdateSettlementRequest`, `SettlementResponse`, `ListSettlementsResponse`, `CreatedInviteResponse`, `ListInvitesResponse`, `RestoreRoomRequest`, `RestoreCardRequest`, `UpdateCardPayloadRequest`.
  - Nuevos contratos de dominio: `LifecyclePolicyConfig`, `LifecyclePolicyValidator` y método `SettlementCalculator.validateSettlementParties`.
- **`:shared-domain` (`com.miscompras.core.domain`):**
  - Nueva implementación pura KMP `DefaultLifecyclePolicyValidator` (usando `nowEpochMs: Long` explícito) y soporte de `validateSettlementParties` en `DefaultSettlementCalculator`.
- **Pruebas:** suites Kotest `DomainSyncModelsTest`, `DomainSyncContractsTest` y `LifecycleAndSettlementPolicyTest`.

## [0.2.3] - 2026-12-24

### Added
- **`:shared-contracts` (`PaginationContracts.kt`):** contratos genéricos de paginación por cursor (`SequencePageRequest` y `SequencePageResult<T>`) con KDoc completo y suite Kotest `PaginationContractsTest` validando límites exactos y rechazos agresivos (`limit = 100_000`, `Int.MAX_VALUE`, cursores negativos).

## [0.2.2] - 2026-12-24

### Added
- **`:shared-models` (`E2eeBoundary.kt`):** campos retrocompatibles `schemaVersion` (`schema_version`) y `aad` opcional en `EncryptedEnvelope`, más `DefaultEncryptionAlgorithms` documentado como *fallback* interno/pruebas.
- **`:shared-contracts` (`EnvelopePolicyConfig`, `EnvelopeValidator`):** configuración inyectable por constructor (`.properties` / variables de entorno) y contrato Zero-Knowledge para validación estructural de sobres y tamaños de blobs multimedia (`Long`).
- **`:shared-domain` (`DefaultEnvelopeValidator`):** implementación SOLID con KDoc completo y suite Kotest `EnvelopeValidatorTest` cubriendo límites exactos, cargas agresivas (`1 GiB+`, `Long.MAX_VALUE`), políticas estrictas personalizadas y retrocompatibilidad JSON `0.1.x`.

## [0.2.1] - 2026-12-24

### Added
- **`:shared-contracts` (`ApiErrorCode`):** códigos transversales de frontera (`INVALID_PAYLOAD`, `VALIDATION_ERROR`, `FORBIDDEN`, `RATE_LIMIT_EXCEEDED`, `INVALID_ENCRYPTED_ENVELOPE`, `SERVICE_UNAVAILABLE`) con KDoc completo.
- **`:shared-contracts` (`ApiLimits`):** constantes predeterminadas de referencia (`MIN_KEY_VERSION`, `CURRENT_ENVELOPE_SCHEMA_VERSION`, `DEFAULT_MAX_MEDIA_BLOB_BYTES` en `Long`, `DEFAULT_TIMELINE_PAGE_SIZE`, `MAX_TIMELINE_PAGE_SIZE`, `MAX_OFFLINE_MUTATIONS_BATCH`) documentadas como *fallbacks* configurables desde `.properties` / variables de entorno.
- **Documentación técnica:** `docs/CORE_0_2_CONTRACTS_AND_CONFIG.md` y `docs/TESTING_AND_STRESS_STRATEGY.md`.
- **Pruebas:** suite Kotest `BoundaryErrorsAndLimitsTest`.

## [0.1.0] - 2026-12-23

### Added
- **`:shared-models` (`com.miscompras.core:shared-models`):**
  - `CoreJson` and `createCoreJson()` factory (`ignoreUnknownKeys = true`, `encodeDefaults = true`, `classDiscriminator = "event_type"`).
  - Pure E2EE boundary models (`EncryptedEnvelope`, `MediaRef`), decrypted private payloads (`RoomMetadataContent`, `CardContent`, `DecisionPingReplyContent`, `PaymentMethodDescriptor`, `MemberSplitEntry`, `RoomSettlementContent`), enums, and operational DTOs (`RoomSummaryDto`, `RoomMemberDto`, `CardDto`, `TimelineEntryDto`, `InviteAuditDto`, `OwnUserProfileDto`, `UserPreferencesDto`, `SettlementBalance`, `BootstrapConfigDto`, `FeatureFlagsConfig`).
  - `InviteDurationPreset` as `@Serializable @JvmRecord data class` wrapping `kotlin.time.Duration` (with `TWO_HOURS`, `FOUR_HOURS`, `TWENTY_FOUR_HOURS`, `THREE_DAYS`).
  - Bifurcated room lifecycle model (`RoomLifecycleMode.isEphemeral`, `RoomSummaryDto.isImmutableRecord`, `RoomSummaryDto.isDeleted` tombstone).
- **`:shared-contracts` (`com.miscompras.core:shared-contracts`):**
  - Wire constants (`ApiHeaders`, `ApiLimits`, `ApiRoutes`), standardized errors (`ApiErrorCode`, `ApiErrorResponse`), data-only `PushDataPayload`, 27 `Request`/`Response` pairs, and polymorphic `RoomEvent` (25 SSE subtypes inside `RoomEventEnvelope`).
  - Domain contracts package (`com.miscompras.core.contracts.domain`) with exhaustive `PolicyDecision` and all 13 behavioral interfaces (`RoomStateMachine`, `CardStateMachine`, `TextSanitizer`, `CardValidator`, `ModerationPolicy`, `AccessPolicy`, `ConflictResolver`, `OfflineReconciler`, `SettlementCalculator`, `RoomMetricsCalculator`, `GalleryClassifier`, `InvitePolicy`, `CacheEvictionPolicy`).
- **`:shared-domain` (`com.miscompras.core:shared-domain`):**
  - SOLID `Default*` implementations with constructor dependency injection for state machines, Delete-Wins conflict resolution, differential offline reconciliation, integer `Long` cent settlement calculations, semantic note truncation (200/250 chars), moderation, invite expiration, metrics, and LRU cache eviction.
- **Quality & Release Tooling:**
  - Kotest + `kotest-property` + MockK test suites, ktlint formatting/checks, Kover coverage verification (`koverVerify`), Kotlin `abiValidation` (`checkKotlinAbi`), and automated GitHub Packages publishing via `.github/workflows/publish.yml`.

[Unreleased]: https://github.com/LinkFalcon0921/miscompras-shared-core/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/LinkFalcon0921/miscompras-shared-core/releases/tag/v0.1.0
