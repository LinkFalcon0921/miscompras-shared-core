package com.miscompras.core.contracts

import com.miscompras.core.models.CoreJson
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PaginationContractsTest :
    StringSpec({
        "SequencePageRequest accepts defaults, exact bounds, and extreme valid Long cursors" {
            val defaultReq = SequencePageRequest()
            defaultReq.afterSequence shouldBe null
            defaultReq.limit shouldBe ApiLimits.DEFAULT_TIMELINE_PAGE_SIZE

            val minReq = SequencePageRequest(afterSequence = 0L, limit = 1)
            val maxReq = SequencePageRequest(afterSequence = Long.MAX_VALUE, limit = ApiLimits.MAX_TIMELINE_PAGE_SIZE)

            CoreJson.decodeFromString<SequencePageRequest>(CoreJson.encodeToString(minReq)) shouldBe minReq
            CoreJson.decodeFromString<SequencePageRequest>(CoreJson.encodeToString(maxReq)) shouldBe maxReq
        }

        "SequencePageRequest rejects negative cursors and aggressive/massive page limits" {
            listOf(-1L, Long.MIN_VALUE).forEach { invalidCursor ->
                shouldThrow<IllegalArgumentException> {
                    SequencePageRequest(afterSequence = invalidCursor, limit = 10)
                }
            }

            listOf(
                0,
                -1,
                Int.MIN_VALUE,
                ApiLimits.MAX_TIMELINE_PAGE_SIZE + 1,
                100_000,
                Int.MAX_VALUE,
            ).forEach { invalidLimit ->
                shouldThrow<IllegalArgumentException> {
                    SequencePageRequest(afterSequence = 0L, limit = invalidLimit)
                }
            }
        }

        "SequencePageResult round-trips generically with CoreJson" {
            val page =
                SequencePageResult(
                    items = listOf("event-1", "event-2"),
                    nextSequence = 42L,
                    hasMore = true,
                )
            val encoded = CoreJson.encodeToString(page)
            CoreJson.decodeFromString<SequencePageResult<String>>(encoded) shouldBe page
        }
    })
