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
  * `auto-pr-to-develop.yml`: Al hacer `push` a cualquier rama de trabajo (`branches-ignore: [develop, staging, master, main]`), abre automáticamente un PR hacia `develop` si no existe.
  * `ci.yml`: En PRs hacia `develop`, `staging` y `master`, ejecuta `validate-branch-flow` siempre y `build-and-test` (`./gradlew ktlintCheck check koverVerify`) **únicamente** cuando la base es `develop` (sin repetir builds redundantes en `staging`/`master`).
  * `promote-to-staging.yml`: Al recibir `push` en `develop`, abre automáticamente el PR `develop` → `staging` si hay commits nuevos.
  * `promote-to-master.yml`: Al recibir `push` en `staging`, abre automáticamente el PR `staging` → `master` si hay commits nuevos.
  * `publish.yml`: Al hacer push de un tag SemVer (`v*.*.*`) sobre un commit de `master`, ejecuta verificación completa (`ktlintCheck check koverVerify checkKotlinAbi`) y publica en **GitHub Packages**.

### Flujo de ramas, Rulesets y estrategia de merge

| Transición permitida | Trigger / Auto-PR | Checks requeridos (Rulesets) | Estrategia de merge |
| :--- | :--- | :--- | :--- |
| `<rama-trabajo>` → `develop` | `auto-pr-to-develop.yml` (`push`) | `validate-branch-flow` + `build-and-test` | **Squash** |
| `develop` → `staging` | `promote-to-staging.yml` (`push` en `develop`) | `validate-branch-flow` | **Merge commit** |
| `staging` → `master` | `promote-to-master.yml` (`push` en `staging`) | `validate-branch-flow` | **Merge commit** |
| Tag `v*.*.*` en `master` | `publish.yml` (`push` tag) | Verificación completa + publicación | N/A (release) |

> [!NOTE]
> Configura el secret `PROMOTION_TOKEN` (PAT fine-grained o GitHub App con permisos `contents: read` y `pull-requests: write`) si las ramas protegidas tienen *Required Status Checks*, para que los PRs creados automáticamente disparen `ci.yml` (como respaldo, los workflows usan `GITHUB_TOKEN`).

---

## 🚀 Instalación y Consumo (`RepoBackend` / `RepoAndroid`)

### 1. Credenciales locales en `~/.gradle/gradle.properties`
> [!IMPORTANT]
> **GitHub Packages Maven exige autenticación incluso en repositorios públicos.** Todo desarrollador debe configurar un Personal Access Token (PAT) con permiso `read:packages` en `~/.gradle/gradle.properties`:

```properties
gpr.user=TU_USUARIO_GITHUB
gpr.key=ghp_TU_TOKEN_CON_READ_PACKAGES
```

### 2. Repositorio en `settings.gradle.kts` (`RepoBackend` y `RepoAndroid`)
Copia este bloque en `settings.gradle.kts` (incluye respaldo automático a `GITHUB_ACTOR` / `GITHUB_TOKEN` para ejecutores de CI):

```kotlin
dependencyResolutionManagement {
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/linkfalcon0921/miscompras-shared-core")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                    ?: providers.gradleProperty("gpr.user").orNull
                password = System.getenv("GITHUB_TOKEN")
                    ?: providers.gradleProperty("gpr.key").orNull
            }
        }
        mavenCentral()
    }
}
```

> [!TIP]
> **Si el repositorio se vuelve privado:** recuerda habilitar **Manage Actions access** en la configuración del paquete en GitHub Packages (agregando `RepoBackend` y `RepoAndroid` con rol **Read**) para que `GITHUB_TOKEN` en sus workflows de CI pueda descargar las dependencias.

### 3. Dependencias en `build.gradle.kts`
```kotlin
dependencies {
    implementation("com.miscompras.core:shared-models:0.1.0")
    implementation("com.miscompras.core:shared-contracts:0.1.0")
    implementation("com.miscompras.core:shared-domain:0.1.0")
}
```

### 4. Alternativas para desarrollo local sin publicar
* **Composite Build (`includeBuild`, recomendado):** agrega la siguiente línea en el `settings.gradle.kts` de `RepoBackend` o `RepoAndroid` para que Gradle sustituya automáticamente las coordenadas `com.miscompras.core:shared-*` por tu copia local sin modificar `build.gradle.kts`:
  ```kotlin
  includeBuild("../miscompras-shared-core")
  ```
* **Caché local (`mavenLocal`):** ejecuta `./gradlew publishToMavenLocal -Pversion=0.1.0-local` y añade `mavenLocal()` antes de `mavenCentral()` en `repositories`.

---

## 🏷️ Cómo cortar un Release desde `master`

### Regla Obligatoria de Versionado (`MAJOR.MINOR.HOTFIX`)
Todo cambio de código en `:shared-models`, `:shared-contracts`, `:shared-domain` o `buildSrc` **debe** actualizar `version` en [gradle.properties](./gradle.properties) y documentarse en [CHANGELOG.md](./CHANGELOG.md) en el mismo commit/PR (verificado automáticamente por `validate-version-bump` en `ci.yml`):
- **`MAJOR` (`X.0.0`):** cambio incompatible en API/ABI, contratos o frontera E2EE.
- **`MINOR` (`x.Y.0`):** nueva funcionalidad retrocompatible.
- **`HOTFIX` (`x.y.Z`):** corrección de errores, parches internos o ajustes sin cambio de contrato público.

> Ningún PR con cambios de código puede aprobarse ni mergearse si `version` no supera estrictamente la versión de `develop` / último tag publicado.

### Convención de commits (Conventional Commits)
Usa prefijos estándar (`feat:`, `fix:`, `refactor:`, `docs:`, `test:`, `chore:`, `ci:`) para que los resúmenes automáticos de PR, [CHANGELOG.md](./CHANGELOG.md) y GitHub Releases se generen limpios.

### Checklist corto de corte de versión
1. Actualiza [CHANGELOG.md](./CHANGELOG.md) moviendo la sección `[Unreleased]` a `[X.Y.Z] - YYYY-MM-DD` y añade los enlaces de comparación antes de promover a `master`.
2. Al abrir el PR `staging` → `master`, `prepare-release-tag.yml` validará el tag disponible `vX.Y.Z` y reservará la etiqueta `release:vX.Y.Z`.
3. Tras aprobar y fusionar en `master`, `auto-tag-on-merge.yml` creará y empujará el tag `vX.Y.Z` (usando `PROMOTION_TOKEN`) y `publish.yml` publicará los 3 artefactos en GitHub Packages junto al GitHub Release oficial.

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
