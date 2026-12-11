package com.rex.api.pub.skeleton.converter

import com.rex.api.pub.skeleton.enums.StringEnum
import com.rex.api.pub.skeleton.enums.StringEnumFixture
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

/** JDBC StringEnum 읽기 — 공용 팩토리 하나가 value 로 읽는다(이름 아님). 설정 등록은 `*JdbcConfigurationConversionsTest`. */
class StringEnumReadingConverterFactoryTest : BehaviorSpec({
    val factory = StringEnumReadingConverterFactory()

    Given("팩토리") {
        val converter = factory.getConverter(StringEnumFixture::class.java)

        Then("컬럼 문자열(value)을 enum 으로 바꾼다") {
            converter.convert("first-value") shouldBe StringEnumFixture.FIRST
        }

        Then("이름·미등록 값은 IllegalArgumentException") {
            shouldThrow<IllegalArgumentException> { converter.convert("FIRST") }
            shouldThrow<IllegalArgumentException> { converter.convert("unknown") }
        }

        Then("enum 이 아닌 StringEnum 타입은 IllegalArgumentException") {
            shouldThrow<IllegalArgumentException> { factory.getConverter(StringEnum::class.java).convert("first-value") }
        }
    }
})