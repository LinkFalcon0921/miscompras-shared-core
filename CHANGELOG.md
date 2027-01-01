# Changelog

All notable changes to `miscompras-shared-core` are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.8.1] - 2027-01-01

### Removed
- **`:shared-models` (`OperationalDtos.kt`):** eliminados los campos legacy `flagsMap` (`flags_map`) y `keyRotationOnEphemeralExpiry` (`key_rotation_on_ephemeral_expiry`) de `FeatureFlagsConfig` (reemplazados por `BootstrapConfigDto.flagSnapshot` en `GET /v1/bootstrap/config`), conservando únicamente `allowedInviteDurations` (`allowed_invite_durations`) mientras se migra a un campo dedicado de `BootstrapConfigDto`.
- **Pruebas:** actualizado `FeatureFlagModelsTest` para construir `FeatureFlagsConfig()` sin `flagsMap`.

## [0.8.0] - 2026-12-26

### Changed
- **`:shared-contracts` (`com.miscompras.core.contracts`):**
  - Migrado `GetRoomSnapshotResponse` en [Contracts.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/Contracts.kt) a los DTOs Zero-Knowledge `0.6.0+` de `:shared-models`: `room: RoomDto`, `members: List<RoomMemberSummaryDto> = emptyList()`, `cards: List<CardRecordDto> = emptyList()`, `settlements: List<SettlementDto> = emptyList()`, `snapshotSequence: Long` (`snapshot_sequence`) y `serverTimeEpochMs: Long` (`server_time_epoch_ms`), reemplazando `roomSummary`, `RoomMemberDto`, `CardDto` y el campo singular legacy `encryptedSettlement`.
  - Agregadas invariantes `init` en `GetRoomSnapshotResponse`: `snapshotSequence >= 0L`, `serverTimeEpochMs >= 0L` y `snapshotSequence >= room.currentSequence`.
  - Compatibilidad preservada sin cambios disruptivos en `FlagSnapshot`, `FlagEntry`, `FlagAccessError`, `StandardErrorResponse`, `ErrorHandlerChainLink` y `BootstrapConfigDto`.
- **Pruebas:** nuevos casos Kotest en `RestApiContractsTest` verificando round-trip JSON (`CoreJson`) en `snake_case`, valores por defecto, ausencia de campos legacy/sensibles e invariantes `init` de `GetRoomSnapshotResponse`.

### Deprecated
- **`:shared-contracts` y `:shared-domain`:** marcados como `@Deprecated` (diferidos por YAGNI hasta definir un batch offline Zero-Knowledge explícito) los tipos legacy `0.1.0` de reconciliación offline: `OfflineMutationDto`, `ReconcileOfflineBatchRequest`, `ReconcileOfflineBatchResponse`, `OfflineReconciler`, `DefaultOfflineReconciler`, `OfflineReconcileResult` y `AppliedMutationRecord`.

## [0.7.1] - 2026-12-26

### Added
- **`:shared-models` (`com.miscompras.core.models`):**
  - `FlagPlatform.fromWireOrNull(raw: String?)` para parseo case-insensitive uniforme de `"MOBILE"` / `"BACKEND"` en headers y query params.
  - Nuevo `enum class FlagActionPrefix` (`IS`, `LIST`, `BODY`, `SYSTEM_COUNT`, `TEXT`, `MODE`) con prefijos canónicos (`keyPrefix`, `envPrefix`, `propertyPrefix`), `expectedType: FlagValueType` y helper `matchByKey(key)`.
- **`:shared-contracts` (`com.miscompras.core.contracts`, `com.miscompras.core.contracts.flags`):**
  - Nuevas constantes wire en [ApiConstants.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/ApiConstants.kt): `ApiHeaders.FLAG_PLATFORM` (`"X-Flag-Platform"`), `ApiHeaders.BACKEND_BOOTSTRAP_SECRET` (`"X-Backend-Bootstrap-Secret"`) y `ApiQueryParams.PLATFORM` (`"platform"`).
  - Nuevos puertos puros en [FeatureFlagContracts.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/flags/FeatureFlagContracts.kt): `ScopedFlagManagerFactory`, `FlagEnvironmentKeyMapper` y `FlagValueParser` (sin acoplamiento a `AppConfig`, `ConfigSource`, Koin ni Ktor).
- **`:shared-domain` (`com.miscompras.core.domain`):**
  - Implementaciones puras KMP: `DefaultFlagEnvironmentKeyMapper` (con aliases/claves configurables y `parseFlagEnvironmentOrNull`), `DefaultFlagValueParser` (parseo tipado con soporte CSV para listas JSON y registro por clave `FlagEntry.Failed(FLAG_TYPE_MISMATCH)`) y `DefaultScopedFlagManagerFactory`.
- **Pruebas:** nuevas suites Kotest `FlagActionPrefixAndPlatformTest` y `FeatureFlagUtilitiesTest`.

## [0.7.0] - 2026-12-26

### Added
- **`:shared-models` (`com.miscompras.core.models`):**
  - Nuevos modelos puros KMP de Feature Flags en [FeatureFlagModels.kt](shared-models/src/main/kotlin/com/miscompras/core/models/FeatureFlagModels.kt):
    - `enum class FlagPlatform` (`MOBILE`, `BACKEND`; sin `WEB`).
    - `enum class FlagEnvironment` (`DEV`, `STAGING`, `PROD`).
    - `enum class FlagValueType` (`BOOLEAN`, `STRING`, `LONG`, `JSON`) y `sealed interface FlagValue` (`BooleanValue`, `StringValue`, `LongValue`, `JsonValue` respaldado por `JsonElement`) con `FlagValueSerializer` dedicado (`{"type": "...", "value": ...}`) inmune al discriminador global `event_type` de `CoreJson`.
    - `@Serializable data class FlagEntryError` (`code`, `reason`, `details`) y `@Serializable(with = FlagEntrySerializer::class) sealed interface FlagEntry` (`Resolved` -> `{"status": "ok", "data": ...}`, `Failed` -> `{"status": "error", "error": ...}`) inmune a `event_type`.
    - `data class FlagEvaluationContext` (solo metadatos operativos no sensibles, sin tokens, secretos ni `EncryptedEnvelope`).
    - `@Serializable data class FlagSnapshot` (`environment`, `platform`, `revision`, `flags: Map<String, FlagEntry>`, `source` en `snake_case`, más helper `resolvedValues()`) para soportar respuesta parcial por flag sin tumbar el snapshot completo.
  - Vinculación aditiva `flagSnapshot: FlagSnapshot? = null` (`@SerialName("flag_snapshot")`) en `BootstrapConfigDto` (fuente-compatible bajo reglas `0.x`; `GetBootstrapConfigRequest` permanece intacto).
- **`:shared-contracts` (`com.miscompras.core.contracts.flags`):**
  - Taxonomía Zero-Knowledge de errores en [FlagAccessError.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/flags/FlagAccessError.kt): `FlagErrorCodes` (incluyendo `FLAG_TYPE_MISMATCH`), `sealed interface FlagAccessError` (`Offline`, `Timeout`, `Unauthorized`, `Ineligible`, `ProviderUnavailable`) y `FlagAccessException : RuntimeException` con proyección directa a `StandardErrorResponse` (`snake_case`, sin modificar `ApiErrorCode`, `ApiErrorResponse`, `StandardErrorResponse`, `StandardErrorCodes` ni `ErrorHandlerChainLink`).
  - Contratos síncronos puros en [FeatureFlagContracts.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/flags/FeatureFlagContracts.kt): `FlagContextValidator`, `FeatureFlagEvaluator` (con `evaluateEntry` y `evaluateSnapshot(context, expectedTypes)`), `ScopedFlagManager` y `FlagProviderLink` con cadena CoR inmutable `link(...)` con detección de ciclos y cortocircuito de seguridad en `Unauthorized`/`Ineligible`.
  - Intencionalmente fuera de alcance en `0.7.0`: no se incluye `FlagChangeImpact` ni `FlagPlatform.WEB`; cada cliente decide cómo reaccionar ante cambios en `FlagSnapshot` / `revision`.
- **`:shared-domain` (`com.miscompras.core.domain`):**
  - Implementaciones puras SOLID (sin SDKs externos ni referencias literales a infraestructura o proveedores concretos en código de producción): `DefaultFlagContextValidator`, `DefaultFeatureFlagEvaluator` (reporta `FLAG_TYPE_MISMATCH` por flag en `FlagEntry.Failed` y reserva `Ineligible` para elegibilidad/contexto), `DefaultScopedFlagManager` (soporte por defecto de claves planas exactas + `separator` y `allowedKeys` opcionales + `childScope`), `SnapshotFlagProviderLink` y `DefaultFlagAccessErrorHandlerLink` (extendiendo `ErrorHandlerChainLink<C, StandardErrorResponse>`).
- **Pruebas:** nuevas suites Kotest `FeatureFlagModelsTest`, `FeatureFlagContractsTest` y `FeatureFlagDomainTest` cubriendo serialización `snake_case`, proveedor mockeado `"unleash"` en cadena, propagación de excepciones tipadas, proyección a `StandardErrorResponse`, aislamiento `DEV`/`PROD` en `ScopedFlagManager` y validación Zero-Knowledge de contexto.

### Deprecated
- **`:shared-models` (`OperationalDtos.kt`):** `FeatureFlagsConfig` marcado como `@Deprecated` (retiro previsto en `0.8.x`/`0.9.x` tras migración de backend); su mapa de flags se reemplaza por `BootstrapConfigDto.flagSnapshot`, y `allowedInviteDurations` junto con `keyRotationOnEphemeralExpiry` deberán promoverse a campos dedicados de `BootstrapConfigDto` antes de su retiro.

## [0.6.1] - 2026-12-25

### Added
- **`:shared-contracts` (`com.miscompras.core.contracts`):**
  - Nuevo contrato estándar Zero-Knowledge de errores en [StandardErrorContract.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/StandardErrorContract.kt) (100% aditivo, manteniendo intactos `ApiErrorCode` y `ApiErrorResponse` de `0.6.0`):
    - `enum class ErrorCategory` (`AUTH`, `VALIDATION`, `NOT_FOUND`, `CONFLICT`, `RATE_LIMIT`, `DEPENDENCY`, `INTERNAL`).
    - `@Serializable data class StandardErrorResponse` con `@SerialName` en `snake_case` (`code`, `category`, `message`, `request_id`, `retry_after_seconds`, `details`).
    - `object StandardErrorCodes` unificado con los nombres canónicos ya publicados en `ApiErrorCode` (`UNAUTHORIZED`, `FORBIDDEN`, `VALIDATION_ERROR`, `NOT_FOUND`, `OPTIMISTIC_LOCK_CONFLICT`, `IDEMPOTENCY_CONFLICT`, `RATE_LIMIT_EXCEEDED`, `SERVICE_UNAVAILABLE`, `INTERNAL_ERROR`).
    - Helper exhaustivo `fun ApiErrorCode.toErrorCategory(): ErrorCategory` cubriendo los 36 códigos del dominio.
  - Nueva base genérica pura de Chain of Responsibility en [ErrorHandlerChainLink.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/ErrorHandlerChainLink.kt): `abstract class ErrorHandlerChainLink<C, R>` con `handle(cause, context)`, `tryHandle(cause, context)` y `companion object { link(first, vararg chain) }` con prevención de ciclos.
- **Pruebas:** nuevas suites Kotest `StandardErrorContractTest` y `ErrorHandlerChainLinkTest` cubriendo serialización JSON `snake_case`, valores por defecto, unificación de `StandardErrorCodes`, mapeo exhaustivo `toErrorCategory()` y orden/cortocircuito de `ErrorHandlerChainLink.link(...)`.

## [0.6.0] - 2026-12-25

### Added
- **`:shared-models` (`com.miscompras.core.models`):**
  - Nuevos DTOs *wire* Zero-Knowledge oficiales para la API REST `0.6.0+` en [OperationalDtos.kt](shared-models/src/main/kotlin/com/miscompras/core/models/OperationalDtos.kt): `RoomDto`, `RoomMemberSummaryDto` (sin exponer `encryptedMemberKey` de terceros), `CardRecordDto` y `TimelineEventDto`, todos con timestamps `*EpochMs: Long`.
- **`:shared-contracts` (`com.miscompras.core.contracts`):**
  - Nuevas constantes en [ApiConstants.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/ApiConstants.kt):
    - `ApiHeaders.IDEMPOTENCY_REPLAYED` (`"X-Idempotency-Replayed"`).
    - `ApiQueryParams.LIMIT`, `INCLUDE_DELETED`, `EXPECTED_VERSION` y `PAYMENT_STATUS`.
    - `ApiRoutes`: `ROOM_RESTORE`, `ROOM_MEMBERS`, `ROOM_MEMBER_BY_ID`, `ROOM_MEMBER_ROLES`, `ROOM_MEMBER_PAYMENT`, `ROOM_INVITE_BY_ID`, `INVITE_REDEEM` (`"/v1/invites/redeem"`), `ROOM_CARD_BY_ID`, `ROOM_CARD_RESTORE`, `ROOM_SETTLEMENTS` y `ROOM_SETTLEMENT_BY_ID`.
  - Nuevos contratos REST unificados (sin `idempotency_key` ni `room_id` duplicados en el body, y sin `sequence_number` en respuestas de miembros) en [Contracts.kt](shared-contracts/src/main/kotlin/com/miscompras/core/contracts/Contracts.kt):
    - **Rooms:** `CreateRoomRequest`, `UpdateRoomRequest`, `RoomResponse`, `ListRoomsResponse` (conservando `RestoreRoomRequest`).
    - **Members:** `UpdateMemberRolesRequest`, `UpdateMemberPaymentRequest`, `RoomMemberResponse`, `ListRoomMembersResponse`.
    - **Invites:** `CreateInviteRequest`, `RedeemInviteRequest`, `RedeemedInviteResponse` (conservando `CreatedInviteResponse` y `ListInvitesResponse`).
    - **Cards:** `CreateCardPayloadRequest`, `CardResponse`, `ListCardsResponse` (conservando `UpdateCardPayloadRequest` y `RestoreCardRequest`).
- **Pruebas:** nuevos casos Kotest de round-trip JSON en `DomainSyncModelsTest`, `ContractsSerializationTest` y `RestApiContractsTest`.

### Changed
- **Unificación limpia REST `0.x`:**
  - En `ApiRoutes`, `ROOM_INVITE_REDEEM` (`"/v1/rooms/{roomId}/invites/redeem"`) fue reemplazado por `INVITE_REDEEM` (`"/v1/invites/redeem"`).
  - En `Contracts.kt`, los contratos legacy de Rooms, Members, Invites y Cards (`InitialCardDraftDto`, `CreateRoomRequest` legacy, `CreateRoomResponse`, `UpdateRoomMetadataRequest`/`Response`, `TransitionRoomStateRequest`/`Response`, `DeleteRoomRequest`/`Response`, `CreateInviteTokenRequest`/`Response`, `RedeemInviteTokenRequest`/`Response`, `SetMemberRoleRequest`/`Response`, `CreateCardRequest`/`Response`) fueron reemplazados por los contratos unificados `0.6.0`.
  - Los DTOs legacy en `:shared-models` (`RoomSummaryDto`, `RoomMemberDto`, `CardDto`, `TimelineEntryDto`, `InviteAuditDto`) y los contratos fuera de Fase 3.3 (Snapshot, Reconcile, Pings, Media, Checkout, Account) se conservan temporalmente intactos únicamente para soporte de `:shared-domain` hasta su migración dedicada.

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
