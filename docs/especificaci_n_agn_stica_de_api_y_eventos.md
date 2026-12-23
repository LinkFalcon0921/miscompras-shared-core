# Especificación Agnóstica de API y Eventos (`API_SPEC.md`)

## 1. Convenciones Globales

* **Transporte Abstracto:** Comandos y consultas sobre HTTP/JSON (o equivalente); flujo en vivo sobre SSE (o equivalente).
* **Serialización:** Propiedades Kotlin en `camelCase`, JSON en `snake_case` (`@SerialName`).
* **Autenticación:** JWT con claims mínimos: `sub` (`actor_id`), `actor_type` (`REGISTERED` | `EPHEMERAL_GUEST`), `tier`, `exp`, `jti`.
* **Integridad e Idempotencia:** Cabecera de atestación en Edge Proxy y `Idempotency-Key` (UUID v4) en toda mutación.
* **Formato Temporal y Dinero:** ISO-8601 UTC (`YYYY-MM-DDTHH:MM:SS.sssZ`) y dinero exacto en `Long` (unidad mínima/centavos).

### Sobre Cifrado Estándar (`EncryptedEnvelope`)
```json
{
  "key_version": 1,
  "algorithm": "AEAD_V1",
  "nonce": "base64url",
  "ciphertext": "base64url",
  "byte_length": 184
}
```

---

## 2. Máquinas de Estado

### Ciclo de Vida de Sala (`RoomState`)
```mermaid
stateDiagram-v2
    [*] --> PENDING : CreateRoom (programada / recurrente)
    [*] --> ACTIVE : CreateRoom (inmediata)
    PENDING --> ACTIVE : TransitionRoomState(ACTIVE)
    ACTIVE --> CHECKOUT : StartCheckout
    CHECKOUT --> ACTIVE : CancelCheckout
    CHECKOUT --> CLOSED : FinalizeCheckout
    ACTIVE --> GRACE_PERIOD : Tiempo agotado
    ACTIVE --> CLOSED : TransitionRoomState(CLOSED)
    GRACE_PERIOD --> ACTIVE : OWNER/ADMIN reactiva (< 2h)
    GRACE_PERIOD --> CLOSED : Confirma cierre o vence 2h
    CLOSED --> ACTIVE : Reactivación (solo RECURRENT)
    CLOSED --> ARCHIVED : Política de retención / Purga
    ARCHIVED --> [*]
```

### Ciclo de Vida de Tarjeta (`CardState`)
```mermaid
stateDiagram-v2
    [*] --> PENDING : CreateCard
    [*] --> ALTERNATIVE_PROPOSED : CreateCard (is_alternative=true)
    PENDING --> AWAITING_DECISION : Aparcar / Ping urgente
    ALTERNATIVE_PROPOSED --> AWAITING_DECISION : Solicitar confirmación
    AWAITING_DECISION --> COMPLETED : Aprobada (incl. Inline Action)
    AWAITING_DECISION --> REJECTED : Rechazada (incl. Inline Action)
    AWAITING_DECISION --> PENDING : Reincorporar
    AWAITING_DECISION --> DELETED : Eliminar (DELETE-WINS)
    PENDING --> COMPLETED : Deslizar Derecha (BUYER)
    PENDING --> REJECTED : Deslizar Izquierda (BUYER)
    PENDING --> DELETED : Eliminar
    COMPLETED --> DELETED : Eliminar (DELETE-WINS)
    ALTERNATIVE_PROPOSED --> COMPLETED : Aceptar
    ALTERNATIVE_PROPOSED --> DELETED : Eliminar
    REJECTED --> PENDING : Restaurar
    DELETED --> PENDING : Restaurar (tras cooldown 1-2s)
```

---

## 3. Catálogo de Comandos y Consultas

| Dominio | Operación | Entrada Clave | Salida Clave |
| :--- | :--- | :--- | :--- |
| **Bootstrap** | `GetBootstrapConfig` | `client_version`, `platform`, `actor_token?` | `flags_map`, `routing_config`, `quotas`, `moderation_rules_version`, `ttl_seconds` |
| **Salas** | `CreateRoom` | `encrypted_metadata`, `lifecycle_mode`, `ttl_hours?`, `initial_cards[]` | `room_summary`, `current_sequence` |
| **Salas** | `UpdateRoomMetadata` | `room_id`, `encrypted_metadata` | `sequence_number` |
| **Salas** | `TransitionRoomState` | `room_id`, `target_state` | `room_summary`, `sequence_number` |
| **Salas** | `DeleteRoom` | `room_id` *(solo `OWNER`)* | `ack` |
| **Invitación** | `CreateInviteToken` | `room_id`, `link_expires_in_seconds`, `max_uses`, `membership_type`, `duration_preset?`, `access_duration_seconds?` | `invite_token`, `link_expires_at`, `membership_type` |
| **Invitación** | `RedeemInviteToken` | `room_id`, `invite_token`, `guest_alias?` | `session_jwt`, `room_snapshot`, `assigned_role`, `membership_type`, `access_expires_at?` |
| **Roles** | `SetMemberRole` | `room_id`, `role` (`BUYER` \| `CONSULTANT`) | `member_state`, `sequence_number` |
| **Tarjetas** | `CreateCard` | `room_id`, `client_card_id`, `encrypted_payload`, `is_alternative`, `parent_card_id?` | `card_id`, `state`, `sequence_number` |
| **Tarjetas** | `MutateCardState` | `room_id`, `card_id`, `target_state`, `base_sequence_number`, `encrypted_payload?`, `decision_timeout_seconds?` | `card_state`, `sequence_number` ó `ConflictDeleteWins` |
| **Urgencia** | `SendDecisionPing` | `room_id`, `card_id`, `target_actor_ids?`, `encrypted_prompt?` | `ping_id`, `cooldown_until`, `delivered_via[]` |
| **Urgencia** | `ReplyToDecisionPing` | `room_id`, `card_id`, `ping_id`, `decision` (`APPROVE`\|`REJECT`\|`COMMENT`), `encrypted_note?` | `ack`, `sequence_number` |
| **Presencia** | `SignalComposing` | `room_id`, `is_composing`, `hold_seconds?` | `ack` |
| **Caja** | `StartCheckout` / `CancelCheckout` / `FinalizeCheckout` | `room_id` | `room_state`, `sequence_number` |
| **Reparto** | `UpsertSettlement` | `room_id`, `encrypted_settlement` *(solo `OWNER`/`ADMIN`)* | `sequence_number` |
| **Pagos** | `SetMemberPaymentStatus` | `room_id`, `target_actor_id`, `payment_status`, `proof_media_ref?` | `member_state`, `sequence_number` |
| **Medios** | `RequestMediaUpload` / `RequestMediaDownload` | `room_id`, `card_id?`, `kind` (`MediaKind`), `byte_length`, `checksum_sha256` | `blob_id`, `signed_url`, `expires_at` |
| **Perfil** | `UpdateOwnProfile` / `UpdateUserPreferences` / `DeleteAccount` | `display_name`, `preferences` (`live_alerts`, `notifications`, `cloud_media_backup`, `voice_alerts`) | `profile` / `preferences` / `ack` |
| **Sync** | `GetRoomSnapshot` / `GetRoomTimeline` / `ReconcileOfflineBatch` | `room_id`, `base_sequence_number`, `mutations[]` | `applied[]`, `conflicts[]`, `missing_events[]`, `new_sequence` |

---

## 4. Flujo de Eventos en Tiempo Real (`RoomStreamEvent`)

Discriminador polimórfico JSON: `"event_type"`.

| `event_type` | Datos Clave | Volátil |
| :--- | :--- | :---: |
| `HEARTBEAT` | `server_time_utc` | Sí |
| `ROOM_METADATA_UPDATED` | `room_id`, `encrypted_metadata` | No |
| `ROOM_STATE_CHANGED` | `room_id`, `previous_state`, `new_state`, `reason` | No |
| `ROOM_DELETED` | `room_id`, `deleted_by_actor_id` | No |
| `CHECKOUT_STARTED` | `room_id`, `started_by_actor_id` | No |
| `CHECKOUT_CANCELLED` | `room_id`, `cancelled_by_actor_id` | No |
| `SETTLEMENT_UPDATED` | `room_id`, `encrypted_settlement` | No |
| `MEMBER_PAYMENT_STATUS_CHANGED` | `room_id`, `target_actor_id`, `payment_status`, `proof_media_ref?` | No |
| `CARD_ADDED` | `room_id`, `card_id`, `state`, `is_alternative`, `parent_card_id?`, `priority_inject`, `encrypted_payload` | No |
| `CARD_UPDATED` | `room_id`, `card_id`, `encrypted_payload` | No |
| `CARD_STATE_CHANGED` | `room_id`, `card_id`, `previous_state`, `new_state`, `decision_expires_at_utc?` | No |
| `CARD_DELETED` | `room_id`, `card_id`, `previous_state`, `deleted_by_actor_id`, `restore_cooldown_ms` | No |
| `CARD_RESTORED` | `room_id`, `card_id`, `restored_by_actor_id` | No |
| `DECISION_PING` | `room_id`, `ping_id`, `card_id`, `from_actor_id`, `encrypted_prompt?`, `inline_actions_allowed` | No |
| `DECISION_PING_REPLIED` | `room_id`, `ping_id`, `card_id`, `from_actor_id`, `decision`, `encrypted_note?` | No |
| `MEMBER_JOINED` | `room_id`, `actor_id`, `role`, `membership_type`, `access_expires_at_utc?` | No |
| `MEMBER_ROLE_CHANGED` | `room_id`, `target_actor_id`, `new_role` | No |
| `MEMBER_PRESENCE_CHANGED` | `room_id`, `actor_id`, `presence`, `last_seen_utc` | Sí |
| `MEMBER_COMPOSING` | `room_id`, `actor_id`, `is_composing`, `hold_until_utc?` | Sí |
| `ACCESS_EXPIRED` | `room_id`, `actor_id`, `reason` | No |
| `CONFIG_INVALIDATED` | `domains[]` | Sí |

---

## 5. Catálogo de Errores Estandarizados (`DomainError`)

| Código (`error_code`) | Retryable | Descripción |
| :--- | :---: | :--- |
| `PAYLOAD_BYTE_LIMIT_EXCEEDED` | No | Bloque cifrado supera el techo permitido (~250 chars + overhead). |
| `CONFLICT_DELETE_WINS` | No | Intento de modificar/completar una tarjeta eliminada. |
| `RESTORE_COOLDOWN_ACTIVE` | Sí | Intento de restaurar antes de vencer los 1–2 s. |
| `PING_COOLDOWN_ACTIVE` | Sí | Intento de enviar `SendDecisionPing` dentro del periodo antispam. |
| `EDIT_CUTOFF_PASSED` | No | Edición de horario de cierre con menos de 1 hora restante. |
| `INVITE_EXPIRED_OR_REVOKED` | No | Enlace caducado, revocado o agotado. |
| `MEMBERSHIP_EXPIRED` | No | Membresía `EPHEMERAL` superó `access_expires_at`. |
| `QUOTA_LIMIT_REACHED` | No | Límite de salas, miembros o medios alcanzado. |
| `CLIENT_ATTESTATION_FAILED` | No | Petición fuera de la app oficial. |
| `FORBIDDEN_NOT_OWNER` | No | Acción restringida a `OWNER` (ej. `DeleteRoom`) o `OWNER`/`ADMIN`. |
| `CLOUD_BACKUP_DISABLED` | No | Operación incompatible con `cloud_media_backup_enabled = false`. |
| `INVALID_PAYMENT_AMOUNT` | No | Monto de cierre `<= 0`. |
| `SETTLEMENT_UNBALANCED` | No | Suma de cuotas incluidas distinta al total de la factura. |
| `ACCOUNT_DELETION_REQUIRES_OWNERSHIP_TRANSFER` | No | El usuario posee salas activas que requieren transferencia previa. |