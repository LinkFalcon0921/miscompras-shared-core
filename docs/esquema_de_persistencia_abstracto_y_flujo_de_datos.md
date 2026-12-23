# Esquema de Persistencia Abstracto y Flujo de Datos (`DATA_SCHEMA.md`)

## 1. Principios de Persistencia Agnóstica

Esquema lógico independiente del motor de base de datos. Todo contenido de negocio (títulos de sala/tarjeta, notas, montos de reparto, método de pago y archivos) se almacena cifrado (`EncryptedEnvelope`); solo se exponen metadatos operativos.

* **Flujo de Escritura:** `Cliente -> BFF -> Caché Rápida (estado activo) -> Cola de Mensajería -> Persistencia Primaria (Timeline + Auditoría)`.
* **Eventos Volátiles:** `MEMBER_PRESENCE_CHANGED` y `MEMBER_COMPOSING` viven solo en Caché Rápida con TTL corto (30–60 s).

---

## 2. Modelo Entidad-Relación Abstracto (Servidor)

```mermaid
erDiagram
    ACTOR ||--o{ ROOM_MEMBER : "participa"
    ROOM ||--o{ ROOM_MEMBER : "contiene"
    ROOM ||--o{ CARD : "agrupa"
    ROOM ||--o| ROOM_SETTLEMENT : "liquida"
    ROOM ||--o{ TIMELINE_EVENT : "registra"
    ROOM ||--o{ INVITE_RECORD : "genera"
    CARD ||--o{ MEDIA_BLOB_REF : "adjunta"

    ACTOR {
        string actor_id PK
        string actor_type "REGISTERED | EPHEMERAL_GUEST"
        string display_name
        string email "Privado (solo propia sesión)"
        string subscription_tier
        boolean live_alerts_enabled
        boolean notifications_enabled
        boolean cloud_media_backup_enabled
        boolean voice_alerts_enabled
        datetime created_at
        datetime last_active_at
    }

    ROOM {
        string room_id PK
        blob encrypted_metadata "Título y descripción E2EE"
        string state "PENDING | ACTIVE | CHECKOUT | GRACE_PERIOD | CLOSED | ARCHIVED"
        string lifecycle_mode "EPHEMERAL_TTL | MANUAL_CLOSE | PERMANENT | RECURRENT"
        int current_sequence
        int active_key_version
        string created_by_actor_id FK
        datetime closes_at
        datetime edit_cutoff_at "1h antes de closes_at"
        datetime grace_expires_at "Hasta 2h tras cierre"
        string recurrence_rule "Nullable"
        datetime created_at
    }

    ROOM_MEMBER {
        string room_id PK, FK
        string actor_id PK, FK
        string permission_role "OWNER | ADMIN | MEMBER | EPHEMERAL_GUEST"
        string operational_role "BUYER | CONSULTANT"
        string membership_type "PERMANENT | EPHEMERAL"
        datetime access_expires_at "Nullable"
        string payment_status "NOT_APPLICABLE | PENDING | PAID"
        string payment_proof_blob_id "Nullable"
        datetime joined_at
    }

    ROOM_SETTLEMENT {
        string room_id PK, FK
        int key_version
        blob encrypted_settlement "Total, moneda, método, ticket y reparto (Long centavos)"
        string updated_by_actor_id FK
        datetime updated_at
    }

    CARD {
        string card_id PK
        string room_id FK
        string parent_card_id FK "Nullable"
        string state "PENDING | AWAITING_DECISION | COMPLETED | REJECTED | ALTERNATIVE_PROPOSED | DELETED"
        boolean is_alternative
        int key_version
        blob encrypted_payload "AEAD Envelope"
        int payload_byte_length
        string last_actor_id FK
        datetime decision_expires_at "Nullable"
        datetime last_ping_at "Nullable"
        datetime restore_cooldown_until "Nullable"
        datetime updated_at
    }

    TIMELINE_EVENT {
        string event_id PK
        string room_id FK
        long sequence_number "Unique por room_id"
        string idempotency_key "Unique"
        string card_id FK "Nullable"
        string actor_id FK
        string action
        string previous_state
        string new_state
        blob encrypted_snapshot "Nullable"
        datetime timestamp_utc
    }

    INVITE_RECORD {
        string invite_id PK
        string room_id FK
        string token_hash "Unique"
        string created_by_actor_id FK
        string consumed_by_actor_id FK "Nullable"
        string granted_membership_type "PERMANENT | EPHEMERAL"
        string duration_preset "TWO_HOURS | FOUR_HOURS | TWENTY_FOUR_HOURS | THREE_DAYS"
        string status "ACTIVE | CONSUMED | EXPIRED | REVOKED"
        string consumer_platform "ANDROID | IOS | WEB_FALLBACK"
        datetime expires_at
        datetime consumed_at "Nullable"
        datetime created_at
    }

    MEDIA_BLOB_REF {
        string blob_id PK
        string room_id FK
        string card_id FK "Nullable (para tickets globales)"
        string media_kind "ITEM_REFERENCE | ALTERNATIVE_PHOTO | RECEIPT_TICKET | PAYMENT_PROOF"
        string checksum_sha256
        int byte_length
        string storage_state "UPLOADED | EPHEMERAL | PURGED"
        datetime expires_at
        datetime created_at
    }
```

### Índices Obligatorios
* `TIMELINE_EVENT`: Único `(room_id, sequence_number)` y único `(idempotency_key)`.
* `CARD`: `(room_id, state)`.
* `ROOM`: `(state, closes_at)` y `(state, grace_expires_at)`.
* `ROOM_MEMBER`: `(membership_type, access_expires_at)` y `(room_id, payment_status)`.
* `INVITE_RECORD`: Único `(token_hash)` y compuesto `(room_id, status, created_at)`.
* `MEDIA_BLOB_REF`: `(room_id, media_kind, storage_state)`.

---

## 3. Persistencia Local (Dispositivo Móvil)

* **Clave-Valor / Keystore:** `session_jwt`, `room_keys_map` (cifradas), `bootstrap_flags_cache`, `confirm_on_mark` (toggle local en tienda), `voice_alerts_enabled`, `moderation_dict_version`.
* **Room / SQLite Embebido:** `local_rooms`, `local_cards`, `local_members`, `local_settlements`, `offline_mutation_queue`, `local_media_index` (con columna `category` descifrada localmente para filtros de galería `ALL`, `PRODUCTS`, `RECEIPTS_AND_PROOFS`).
* **Política LRU:** Todas las salas activas + últimas 20 cerradas (o tope de 50 MB), configurable por Feature Flag.
* **Purga Forzada (`ACCESS_EXPIRED`):** Elimina llave de `room_keys_map`, borra filas de la sala en Room y elimina archivos cifrados del sandbox.