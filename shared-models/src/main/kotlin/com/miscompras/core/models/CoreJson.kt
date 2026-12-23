package com.miscompras.core.models

import kotlinx.serialization.json.Json

fun createCoreJson(): Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "event_type"
    }

val CoreJson: Json = createCoreJson()
