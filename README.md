# `miscompras-shared-core`

Librería **Kotlin Multiplatform (KMP)** pura que actúa como la **única fuente de verdad en código** (modelos, contratos API/SSE y lógica de dominio determinista) para el ecosistema **Mis Compras**.

Es consumida simultáneamente por el servidor (**Backend / Ktor JVM**) y la aplicación móvil (**Android / KMP**), garantizando que cualquier cambio de contrato o regla de negocio se valide en tiempo de compilación en ambos extremos.

---

## 🎯 Objetivo

* **Desacoplar el dominio de la infraestructura:** Concentrar entidades, sobres cifrados, contratos de comunicación y validadores sin depender de bases de datos, frameworks HTTP ni SDKs de plataforma.
* **Garantizar Zero-Knowledge (E2EE):** Todo contenido sensible (títulos, notas, montos en centavos, métodos de pago y referencias multimedia) viaja dentro de `EncryptedEnvelope`.
* **Evitar duplicación y desincronización:** Un único paquete versionado con SemVer alimenta tanto al servidor como al cliente móvil.

---

## 📦 Módulos y Funciones

| Módulo | Función Principal | Qué contiene |
| :--- | :--- | :--- |
| **`:shared-models`** | Estructuras de datos inmutables y enums. | Enumeraciones (`RoomState`, `CardState`, `MediaKind`, roles y membresías), `EncryptedEnvelope`, `MediaRef`, payloads descifrados (`CardContent`, `RoomSettlementContent`) y DTOs operativos visibles para el BFF (`RoomSummaryDto`, `RoomMemberDto`, `TimelineEventDto`). |
| **`:shared-contracts`** | Contratos de red y tiempo real. | Pares `Request`/`Response` serializables (Bootstrap/Flags, Salas, Invitaciones, Tarjetas, Pings urgentes, Presencia, `CHECKOUT`, Medios y Usuario), la unión sellada de eventos SSE (`RoomStreamEvent`) y los errores estandarizados (`DomainError`). |
| **`:shared-domain`** | Lógica de negocio pura y determinista. | **`StateTransitionValidator`** (máquinas de estado), **`ConflictResolver`** (precedencia *Delete-Wins*), **`RoomLifecyclePolicy`** (buffer 1h, gracia 2h, expiración efímera), **`CooldownEvaluator`**, **`CardTextProcessor`** (recorte 200/250 chars y detección de duplicados), **`SettlementCalculator`** (dinero exacto en `Long` centavos y `splitEvenly`) y **`AuthorizationPolicy`**. |

> **Restricción estricta:** Ningún módulo importa Android SDK, iOS UIKit, Ktor Server/Client, Room, SQLite, PostgreSQL ni Firebase.

---

## 🛠️ Stack y Requisitos

* **Kotlin:** `2.5.x` (Multiplatform)
* **Java (JDK):** `21`
* **Serialización:** `kotlinx.serialization` (JSON, propiedades `camelCase` en Kotlin y `snake_case` en wire via `@SerialName`)
* **CI/CD:** GitHub Actions (ejecutores **Linux**, sin pipelines macOS en v1.0–v1.2)
  * `ci.yml`: Ejecuta `./gradlew check` en cada *Pull Request*.
  * `publish.yml`: Publica los artefactos en **GitHub Packages** al crear un tag SemVer (`v*.*.*`).

---

## 🚀 Instalación Local (Desarrollo vía Repositorio)

Si quieres clonar el proyecto y probarlo localmente en el Backend o la App móvil antes de publicar un tag:

### 1. Clonar y verificar en Linux/macOS/Windows
```bash
git clone https://github.com/<TU_USUARIO>/miscompras-shared-core.git
cd miscompras-shared-core

# Asegurar uso de JDK 21
./gradlew check
```

### 2. Publicar en el caché local de Maven (`mavenLocal`)
```bash
./gradlew publishToMavenLocal
```

### 3. Consumir desde `RepoBackend` o `RepoMobile`
En el archivo `settings.gradle.kts` del proyecto consumidor:
```kotlin
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        mavenCentral()
    }
}
```

En el `build.gradle.kts` del módulo consumidor:
```kotlin
dependencies {
    implementation("com.miscompras.core:shared-models:1.0.0-SNAPSHOT")
    implementation("com.miscompras.core:shared-contracts:1.0.0-SNAPSHOT")
    implementation("com.miscompras.core:shared-domain:1.0.0-SNAPSHOT")
}
```

---

## 🌐 Consumo Remoto vía GitHub Packages (Sin Servidor Maven Propio)

1. Crea y sube un tag semántico en `main`:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
2. GitHub Actions publicará automáticamente los 3 módulos en el registro del repositorio.
3. En el `settings.gradle.kts` del proyecto consumidor:
   ```kotlin
   dependencyResolutionManagement {
       repositories {
           maven {
               url = uri("https://maven.pkg.github.com/<TU_USUARIO>/miscompras-shared-core")
               credentials {
                   username = System.getenv("GITHUB_ACTOR") ?: providers.gradleProperty("gpr.user").orNull
                   password = System.getenv("GITHUB_TOKEN") ?: providers.gradleProperty("gpr.key").orNull
               }
           }
           mavenCentral()
       }
   }
   ```
4. En el `build.gradle.kts`:
   ```kotlin
   dependencies {
       implementation("com.miscompras.core:shared-models:1.0.0")
       implementation("com.miscompras.core:shared-contracts:1.0.0")
       implementation("com.miscompras.core:shared-domain:1.0.0")
   }
   ```

---

## 📋 Comandos Útiles

| Comando | Descripción |
| :--- | :--- |
| `./gradlew check` | Compila los 3 módulos y ejecuta todas las pruebas unitarias en JVM/Linux. |
| `./gradlew :shared-domain:jvmTest` | Ejecuta únicamente las pruebas de reglas puras de dominio. |
| `./gradlew publishToMavenLocal` | Instala la versión actual en `~/.m2/repository`. |