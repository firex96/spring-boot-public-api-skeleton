package com.rex.api.pub.skeleton.config.persistence

import com.rex.api.pub.skeleton.enums.StringEnumFixture
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.core.convert.support.DefaultConversionService

/** 이 레포의 `jdbcCustomConversions()` 가 공용 StringEnum 읽기 팩토리를 등록했는지 — 빠지면 기본 Enum 이름 변환으로 바뀐다. */
class MainJdbcConfigurationConversionsTest : BehaviorSpec({
    Given("MainJdbcConfiguration.jdbcCustomConversions()") {
        val conversions = MainJdbcConfiguration().jdbcCustomConversions()

        Then("하위 enum 타입도 읽기 대상이고, 이름이 아니라 value 로 읽는다") {
            conversions.hasCustomReadTarget(String::class.java, StringEnumFixture::class.java) shouldBe true
            val conversionService = DefaultConversionService().also(conversions::registerConvertersIn)
            conversionService.convert("second-value", StringEnumFixture::class.java) shouldBe StringEnumFixture.SECOND
        }
    }
})