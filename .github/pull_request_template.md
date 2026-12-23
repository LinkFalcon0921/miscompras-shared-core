## Descripción
<!-- Resume brevemente qué cambia este PR y por qué. -->

## Tipo de cambio
- [ ] `feat`: Nueva funcionalidad / modelo / contrato
- [ ] `fix`: Corrección de bug
- [ ] `docs`: Documentación
- [ ] `refactor` / `test` / `ci` / `chore`

## Checklist de Calidad (Obligatorio)
- [ ] `./gradlew check` pasa localmente en verde.
- [ ] Los módulos `:shared-models`, `:shared-contracts` y `:shared-domain` mantienen pureza KMP (sin Android SDK, iOS UIKit, Ktor, BD ni UI).
- [ ] Se respeta Zero-Knowledge E2EE (sin texto plano ni montos en logs/push).
- [ ] Si altera modelos, contratos o reglas compartidas, se actualizó la especificación en `docs/` y se indicó el impacto en Mobile y Backend.
- [ ] Incluye pruebas unitarias / de contrato ejecutables en Linux.
