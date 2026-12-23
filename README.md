# `miscompras-shared-core`

Librería JVM pura (**Kotlin `2.5.0` / Java `21`**) que actúa como la **única fuente de verdad en código** (modelos, contratos API/SSE y lógica de dominio determinista) para el ecosistema **Mis Compras**.

Es consumida simultáneamente por el servidor (**Backend / Ktor JVM**) y la aplicación móvil (**Android**), garantizando que cualquier cambio de contrato o regla de negocio se valide en tiempo de compilación en ambos extremos.

---

## 🎯 Objetivo y Reglas Clave

* **Desacoplar el dominio de la infraestructura:** Concentrar entidades, sobres cifrados, contratos de comunicación y validadores sin depender de Android SDK, Ktor, bases de datos ni red.
* **Garantizar Zero-Knowledge (E2EE):** Todo contenido sensible (títulos, notas, montos en centavos `Long`, métodos de pago y referencias multimedia) viaja dentro de `EncryptedEnvelope`.
* **Duraciones tipadas:** `InviteDurationPreset` está implementado como `@JvmRecord data class InviteDurationPreset(val duration: kotlin.time.Duration)` (en lugar de `enum class`).
* **Ciclo de vida bifurcado:**
  * **Sala efímera (`EPHEMERAL_TTL`):** al cerrarse (`CLOSED` / `ARCHIVED`), pasa a registro histórico inmutable de solo lectura (`isImmutableRecord = true`, `ROOM_IMMUTABLE_RECORD`).
  * **Sesión común (`MANUAL_CLOSE`, `PERMANENT`, `RECURRENT`):** borrado lógico (*tombstone*) condicional solo por `OWNER`, preservando `MemberPaymentStatus`, `SettlementBalance` y `RoomSettlementContent`.

---

## 📦 Módulos y Versionado

- **Versión inicial:** `0.1.0` (política SemVer `v*.*.*` desde la rama de producción `master`).

| Módulo | Coordenada Maven (`com.miscompras.core`) | Qué contiene |
| :--- | :--- | :--- |
| **`:shared-models`** | `com.miscompras.core:shared-models:0.1.0` | `CoreJson`, enums, `InviteDurationPreset`, `EncryptedEnvelope`, `MediaRef`, payloads descifrados y DTOs operativos. |
| **`:shared-contracts`** | `com.miscompras.core:shared-contracts:0.1.0` | `ApiHeaders`/`ApiLimits`/`ApiRoutes`, `ApiErrorCode`/`ApiErrorResponse`, pares `Request`/`Response`, `PushDataPayload` y `RoomEvent` (25 subtipos SSE). |
| **`:shared-domain`** | `com.miscompras.core:shared-domain:0.1.0` | Implementaciones de lógica de negocio pura y determinista sin dependencias de infraestructura. |

---

## 🛠️ Stack y CI/CD

* **Kotlin:** `2.5.0` (JVM-only) · **Java:** `21` · **Serialización:** `kotlinx-serialization-json` `1.13.0`
* **Calidad:** `ktlint` `15.0.1`, Kotest `6.2.7`, MockK `1.14.13`, Kover `0.9.11` (`koverVerify`), Kotlin `abiValidation` (`checkKotlinAbi`).
* **Workflows (Linux):**
  * `ci.yml`: Valida flujo de ramas (`feature/* -> develop -> staging -> master`) y ejecuta `./gradlew ktlintCheck check koverXmlReport koverVerify checkKotlinAbi`.
  * `publish.yml`: Al hacer push de un tag SemVer (`v*.*.*`) sobre un commit de `master`, ejecuta verificación completa y publica en **GitHub Packages**.

---

## 🚀 Consumo desde `RepoBackend` / `RepoAndroid`

### Opción A — Composite Build local (`includeBuild`)
En el `settings.gradle.kts` del proyecto consumidor:
```kotlin
includeBuild("../miscompras-shared-core")
```

### Opción B — Caché local (`mavenLocal`)
```bash
./gradlew publishToMavenLocal -Pversion=0.1.0-local
```
En el `settings.gradle.kts` consumidor:
```kotlin
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        mavenCentral()
    }
}
```

### Opción C — GitHub Packages (releases `v*.*.*`)
Los repositorios consumidores necesitan un token con permiso `read:packages`:
```kotlin
dependencyResolutionManagement {
    repositories {
        maven {
            url = uri("https://maven.pkg.github.com/linkfalcon0921/miscompras-shared-core")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: providers.gradleProperty("gpr.user").orNull
                password = System.getenv("GITHUB_TOKEN") ?: providers.gradleProperty("gpr.key").orNull
            }
        }
        mavenCentral()
    }
}
```

En `build.gradle.kts`:
```kotlin
dependencies {
    implementation("com.miscompras.core:shared-models:0.1.0")
    implementation("com.miscompras.core:shared-contracts:0.1.0")
    implementation("com.miscompras.core:shared-domain:0.1.0")
}
```

---

## 🏷️ Cómo cortar un Release desde `master`

1. Asegúrate de que `staging` fue validada y fusionada en `master` mediante PR aprobado.
2. En `master` actualizada, crea y sube el tag SemVer:
   ```bash
   git checkout master
   git pull origin master
   git tag v0.1.0
   git push origin v0.1.0
   ```
3. `.github/workflows/publish.yml` validará que el commit pertenezca a `master`, ejecutará todas las verificaciones y publicará los 3 artefactos en GitHub Packages con versión `0.1.0`.

---

## 📋 Comandos Gradle Verificados

| Comando | Descripción |
| :--- | :--- |
| `./gradlew ktlintCheck` | Verifica formato y estilo Kotlin/Gradle. |
| `./gradlew check` | Compila los 3 módulos y ejecuta todas las pruebas Kotest. |
| `./gradlew koverHtmlReport` | Genera el reporte HTML de cobertura en cada módulo. |
| `./gradlew koverVerify` | Valida los umbrales mínimos de cobertura con Kover. |
| `./gradlew checkKotlinAbi` | Verifica compatibilidad binaria contra los dumps `.api` base. |
| `./gradlew publishToMavenLocal` | Instala los artefactos (incluyendo `sourcesJar`) en `~/.m2/repository`. |
