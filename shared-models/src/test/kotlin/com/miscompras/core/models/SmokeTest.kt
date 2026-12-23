package com.miscompras.core.models

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SmokeTest :
    StringSpec({
        "kotest runner and assertions work on JVM" {
            (1 + 1) shouldBe 2
        }
    })
