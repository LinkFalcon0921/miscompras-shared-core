package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.ApiLimits
import com.miscompras.core.models.EncryptedEnvelope
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

class TextAndModerationTest :
    StringSpec({
        "TextSanitizer.truncateNotes never exceeds 250 chars and preserves short notes <= 200" {
            checkAll(Arb.string(0..400)) { raw ->
                val result = TextSanitizer.truncateNotes(raw)
                result.length shouldBeLessThanOrEqual ApiLimits.SEMANTIC_NOTES_MAX_LENGTH
                if (raw.length <= ApiLimits.RECOMMENDED_NOTES_LENGTH) {
                    result shouldBe raw
                }
            }
        }

        "TextSanitizer.normalizeTitle normalizes accents, case, spaces, and punctuation" {
            TextSanitizer.normalizeTitle("  Leche   Deslactosada, 1L! ") shouldBe "leche deslactosada 1l"
            TextSanitizer.normalizeTitle("Café  Águila ") shouldBe "cafe aguila"
        }

        "CardValidator rejects payload exceeding byteLength limit" {
            val valid = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 512)
            CardValidator.validatePayloadSize(valid) shouldBe PolicyDecision.Allowed

            val tooBig = valid.copy(byteLength = ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES + 1)
            CardValidator
                .validatePayloadSize(tooBig)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED
        }

        "ModerationPolicy detects blocked terms case-insensitively" {
            val blocked = listOf("spam", "oferta falsa")
            val ok = ModerationPolicy.evaluate("Traer leche y pan", blocked)
            ok.isAllowed shouldBe true
            ok.matchedTerms shouldBe emptyList()

            val flagged = ModerationPolicy.evaluate("Esto es SPAM con Oferta Falsa!", blocked)
            flagged.isAllowed shouldBe false
            flagged.matchedTerms shouldBe listOf("spam", "oferta falsa")
        }
    })
