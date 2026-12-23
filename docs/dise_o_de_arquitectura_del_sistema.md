# Diseño de Arquitectura del Sistema (`ARCHITECTURE.md`)

## 1. Propósito y Principios Rectores

Este documento define las fronteras arquitectónicas, reglas de seguridad, concurrencia y operación de un sistema distribuido móvil-servidor para la gestión colaborativa en tiempo real de listas de ítems abstractos (inicialmente compras y suministros) mediante tarjetas interactivas, cierre en caja (`CHECKOUT`) y reparto de gastos.

* **Independencia de Infraestructura (Puertos y Adaptadores):** Toda lógica de negocio depende exclusivamente de interfaces abstractas (*Ports*). Motores de base de datos, cachés, transporte de eventos, proveedores push y almacenamiento de objetos son adaptadores intercambiables.
* **Cifrado Híbrido (Zero-Knowledge en contenido, State-Aware en flujo):** El servidor conoce el estado operativo de salas, roles, presencia, pagos (`PAID`/`PENDING`) y tarjetas para orquestar reglas de negocio, notificaciones y auditoría, pero jamás tiene acceso al texto plano, montos ni archivos multimedia.
* **Resiliencia Offline-First:** La pérdida de conectividad no bloquea la interacción local; la divergencia se resuelve mediante reconciliación diferencial en el servidor.
* **Control Dinámico Total:** El ciclo de vida operativo, límites comerciales, capacidades de plataforma y enrutamiento de red están gobernados por un Plano de Control de *Feature Flags*.

---

## 2. Topología Lógica y Fronteras

```mermaid
flowchart TB
    subgraph Device["Dispositivo Móvil (Cliente)"]
        UI["Capa de Presentación<br/>(Expresiva / Motion / Catch-up / Caja)"]
        Core["Core Compartido<br/>(Dominio, E2EE, Cola Offline, Moderación, Reparto)"]
        LocalDB[("Caché Local & Cola")]
        Sandbox[("Sandbox Privado<br/>(Imágenes y Tickets Cifrados)")]
        Adapters["Adaptadores SO<br/>(Cámara, TTS, Push/Inline Actions, Deep Links)"]
        UI <--> Core
        Core <--> LocalDB
        Core <--> Sandbox
        Core <--> Adapters
    end

    subgraph Edge["Perímetro"]
        Proxy["Edge Proxy / Gateway<br/>(TLS, App Attestation, Rate Limit)"]
    end

    subgraph Backend["Servicios Centrales (Agnósticos)"]
        BFF["Backend for Frontend (BFF)<br/>(Comandos, Delete-Wins, Presencia, CHECKOUT, SSE)"]
        Flags["Plano de Control<br/>(Feature Flags, Routing, Cuotas)"]
    end

    subgraph Ports["Puertos de Infraestructura (Intercambiables)"]
        PrimaryDB[("Puerto Persistencia Primaria<br/>(Fuente de Verdad + Timeline)")]
        ReadCache[("Puerto Lectura Rápida<br/>(Réplica / Caché)")]
        ObjStorage[("Puerto Objetos<br/>(Blobs Cifrados)")]
        PushGW["Pasarela Push Externa<br/>(Solo Datos Cifrados)"]
    end

    Core <-->|"Comandos + Stream SSE"| Proxy
    Proxy <--> BFF
    Proxy <--> Flags
    BFF <--> Flags
    BFF -->|"Escritura Transaccional / Cola"| PrimaryDB
    BFF <-->|"Lectura Baja Latencia"| ReadCache
    PrimaryDB -.->|"Replicación / Invalidación"| ReadCache
    BFF -->|"URLs Firmadas"| ObjStorage
    Core -.->|"Upload/Download Directo Cifrado"| ObjStorage
    BFF -->|"Push Data-Only (Estándar / Urgente)"| PushGW
    PushGW -.->|"Despierta Servicio / Inline Reply"| Adapters
```

---

## 3. Modelo de Seguridad, Cifrado E2EE, Roles y Membresías

### Separación de Confianza en Enlaces de Invitación (RFC 3986)

Estructura abstracta del enlace:
`https://{domain}/join/{room_id}?token={signed_invite_token}#{base64url_room_key}`

### Roles de Permiso vs. Roles Operativos en Vivo
* **Permiso en Sala (`RoomPermissionRole`):** `OWNER` (Anfitrión: único autorizado para eliminar la sala), `ADMIN` (puede editar reparto y marcar pagos), `MEMBER` y `EPHEMERAL_GUEST`.
* **Rol Operativo en Vivo (`LiveOperationalRole`):** `BUYER` (Comprador en tienda) y `CONSULTANT` (Consultor a distancia). Cualquier participante autorizado puede alternar su rol operativo en vivo.

### Membresías Efímeras vs. Permanentes y Expiración
Al crear una invitación, se define la caducidad del enlace (`link_expires_at`, con presets `2h`, `4h`, `24h`, `3d`) y el tipo de membresía otorgada:
* **`PERMANENT`:** El usuario permanece en la sala indefinidamente.
* **`EPHEMERAL`:** El usuario recibe un `access_expires_at` definido. Al vencer, el BFF cierra el stream SSE con `ACCESS_EXPIRED`, detiene notificaciones push y rechaza comandos con `MEMBERSHIP_EXPIRED`. El cliente elimina la `room_key` del *Keystore* y purga caché y sandbox local.
* **Rotación de Llaves (`key_version`):** Todo sobre cifrado incluye `key_version`. En salas permanentes/recurrentes donde expire un miembro efímero, el sistema puede rotar a `key_version + 1` distribuida solo a miembros permanentes (vía Feature Flag).

### Frontera de Datos, Dinero Exacto y Moderación
* **Cifrado E2EE (Opaco para el servidor):** Nombre/descripción de sala, título de tarjeta, cantidad, unidad, categoría, **marca sugerida (`suggestedBrand`)**, nota (200 chars / corte 250), pregunta de alternativa, **montos de reparto en enteros mínimos (`Long`)**, **descriptor de método de pago (`type`, `label`, `last4`)** y binarios de imagen/tickets.
* **Visible para el BFF (Metadatos operativos):** `room_id`, `card_id`, `actor_id`, `permission_role`, `operational_role`, `membership_type`, `room_state`, `card_state`, `payment_status` (`NOT_APPLICABLE`, `PENDING`, `PAID`), `presence_state`, `media_kind`, `sequence_number`, `timestamp_utc` y preferencias de notificación.
* **Regla de Cero Texto Plano:** Ningún servidor, log, caché intermedia ni pasarela push externa puede recibir texto descifrado ni montos monetarios.
* **Recorte y Moderación Local:** El cliente recorta notas largas en el último delimitador semántico (`.`, `,`, `\n`, espacio) hasta un techo de 250 caracteres y aplica moderación localmente antes de cifrar.

---

## 4. Gestión de Multimedia, Tickets y Sandbox

1. **Tipos de Medio (`MediaKind`):**
   * `ITEM_REFERENCE`: Foto guía en tarjeta pendiente (puede importarse desde cámara o galería al **crear la sala**).
   * `ALTERNATIVE_PHOTO`: Foto capturada en tienda desde la cámara embebida (*Otra opción*).
   * `RECEIPT_TICKET`: Ticket o factura global de la compra en `CHECKOUT` (cámara o galería).
   * `PAYMENT_PROOF`: Comprobante de pago individual de un miembro.
2. **Aislamiento durante Compra Activa (`ACTIVE`):** Las fotos capturadas en tienda no se escriben en la galería pública del SO; solo se permite **Compartir** vía proveedor temporal. **Importar** desde la galería del teléfono sí está permitido en creación de sala y en cierre/factura.
3. **Galería Interna Post-Cierre (`CLOSED`):** Permite filtrar localmente por sala, categoría descifrada y grupo (`Productos` vs. `Tickets y comprobantes`), y decidir explícitamente **Guardar en galería** o **Compartir**.
4. **Respaldo en la Nube (`cloudMediaBackupEnabled`):** Preferencia sincronizada por usuario en Ajustes que gobierna la retención persistente de blobs cifrados en el Puerto de Objetos.

---

## 5. Flujo de Cierre en Caja (`CHECKOUT`) y Reparto de Gastos

* **Transición de Caja:** `ACTIVE -> CHECKOUT` al pulsar cierre. Se captura el total obligatorio (`Long` centavos), método de pago (`CARD`, `CASH`, `TRANSFER`, `OTHER`) y factura opcional (`RECEIPT_TICKET`).
* **Reparto Cuadrado (Sin Pasarela de Pago):** El registro de reparto es informativo entre participantes. La librería compartida (`SettlementCalculator`) garantiza que la suma de cuotas incluidas iguale exactamente el total, repartiendo residuos de centavos entre los primeros `r` participantes.
* **Permisos:** Solo `OWNER` y `ADMIN` editan el reparto, marcan estados `PAID`/`PENDING` y ejecutan `FinalizeCheckout` (`CHECKOUT -> CLOSED`) o `CancelCheckout` (`CHECKOUT -> ACTIVE`).

---

## 6. Sincronización, Offline, Conflictos y Coordinación en Vivo

* **Reconciliación Diferencial y *Delete-Wins*:** Al reconectar, el BFF compara cada mutación offline desde `base_sequence_number` contra el historial ocurrido y devuelve un delta. `DELETE` siempre prevalece sobre `COMPLETE`, `EDIT` o `ADD_ALTERNATIVE`, disparando alerta visual/nativa y *cooldown* de restauración de 1–2 s.
* **Ping de Decisión Urgente (`AWAITING_DECISION`):** El comprador puede enviar `SendDecisionPing` (con *cooldown* antispam vía Feature Flag). En Android con app cerrada, el push *data-only* cifrado habilita acciones inline (`[Aprobar]`, `[Rechazar]`, `[Responder]`).
* **Presencia y *Mid-Shop Catch-up*:** Presencia pasiva (`ONLINE`/`AWAY`) y señal volátil `MEMBER_COMPOSING` (no persiste en `TIMELINE_EVENT`). Al unirse a una sala `ACTIVE`, el cliente muestra resumen local, advierte duplicados localmente y activa *Pre-Checkout Guard* antes de cerrar si alguien está agregando ítems.

---

## 7. Invariantes para Agentes de Desarrollo

* **INV-01:** Ningún servicio del backend puede persistir, loguear ni enviar por push texto plano de tarjetas, títulos de sala, montos, respuestas ni imágenes sin cifrar.
* **INV-02:** Todo cambio de estado persistente debe registrar su entrada en `TIMELINE_EVENT` (excepción: presencia y `MEMBER_COMPOSING`).
* **INV-03:** Toda operación mutante exige `idempotency_key`.
* **INV-04:** La lógica pura reside en `RepoSharedCore` sin dependencias de red, DB ni SDKs de plataforma.
* **INV-05:** Ante concurrencia, `DELETE` siempre prevalece con emisión de conflicto y `cooldown_ms`.
* **INV-06:** Un miembro `EPHEMERAL` vencido pierde acceso inmediato al stream SSE y a cualquier comando.
* **INV-07:** Todos los montos monetarios se manejan en enteros mínimos (`Long`); prohibido `Double`/`Float`.