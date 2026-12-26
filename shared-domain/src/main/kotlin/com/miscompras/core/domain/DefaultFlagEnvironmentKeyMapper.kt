package com.miscompras.core.domain

import com.miscompras.core.contracts.flags.FlagEnvironmentKeyMapper
import com.miscompras.core.models.FlagEnvironment

/**
 * Pure configurable [FlagEnvironmentKeyMapper] keeping [FlagEnvironment] strictly
 * `{DEV, STAGING, PROD}` while translating custom deployment or test aliases (e.g., `"local"`,
 * `"qa"`, `"development"`, `"preprod"`, `"production"`) and provider environment keys.
 */
class DefaultFlagEnvironmentKeyMapper(
    customAliases: Map<String, FlagEnvironment> = emptyMap(),
    customKeysByEnvironment: Map<FlagEnvironment, String> = emptyMap(),
) : FlagEnvironmentKeyMapper {
    private val normalizedAliases: Map<String, FlagEnvironment> =
        buildMap {
            putAll(DEFAULT_ALIASES)
            customAliases.forEach { (alias, target) ->
                val normalized = alias.trim().lowercase()
                if (normalized.isNotEmpty()) {
                    put(normalized, target)
                }
            }
            customKeysByEnvironment.forEach { (env, key) ->
                val normalized = key.trim().lowercase()
                if (normalized.isNotEmpty()) {
                    putIfAbsent(normalized, env)
                }
            }
        }

    private val keysByEnvironment: Map<FlagEnvironment, String> =
        buildMap {
            putAll(DEFAULT_KEYS)
            customKeysByEnvironment.forEach { (env, key) ->
                val trimmed = key.trim()
                if (trimmed.isNotEmpty()) {
                    put(env, trimmed)
                }
            }
        }

    override fun toFlagEnvironment(rawEnvironment: String?): FlagEnvironment {
        val normalized = rawEnvironment?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return FlagEnvironment.DEV
        return normalizedAliases[normalized] ?: FlagEnvironment.DEV
    }

    override fun toEnvironmentKey(environment: FlagEnvironment): String =
        keysByEnvironment[environment] ?: DEFAULT_KEYS.getValue(environment)

    companion object {
        private val DEFAULT_ALIASES: Map<String, FlagEnvironment> =
            mapOf(
                "dev" to FlagEnvironment.DEV,
                "development" to FlagEnvironment.DEV,
                "local" to FlagEnvironment.DEV,
                "qa" to FlagEnvironment.DEV,
                "test" to FlagEnvironment.DEV,
                "staging" to FlagEnvironment.STAGING,
                "stage" to FlagEnvironment.STAGING,
                "preprod" to FlagEnvironment.STAGING,
                "prod" to FlagEnvironment.PROD,
                "production" to FlagEnvironment.PROD,
            )

        private val DEFAULT_KEYS: Map<FlagEnvironment, String> =
            mapOf(
                FlagEnvironment.DEV to "dev",
                FlagEnvironment.STAGING to "staging",
                FlagEnvironment.PROD to "prod",
            )

        /**
         * Parses a strict canonical environment label (`DEV`/`DEVELOPMENT`, `STAGING`/`STAGE`,
         * `PROD`/`PRODUCTION`), returning `null` for unrecognized strings.
         */
        fun parseFlagEnvironmentOrNull(raw: String?): FlagEnvironment? =
            when (raw?.trim()?.uppercase()) {
                "DEV", "DEVELOPMENT" -> FlagEnvironment.DEV
                "STAGING", "STAGE" -> FlagEnvironment.STAGING
                "PROD", "PRODUCTION" -> FlagEnvironment.PROD
                else -> null
            }
    }
}
