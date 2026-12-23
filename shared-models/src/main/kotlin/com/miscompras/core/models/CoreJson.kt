package com.miscompras.core.models

import kotlinx.serialization.json.Json

val CoreJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "event_type"
    }
