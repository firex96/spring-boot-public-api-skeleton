package com.rex.api.pub.skeleton.config.security

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

/** [extractBearerToken] — 스킴은 대소문자를 구분하지 않고(RFC 9110 §11.1), 다른 스킴·빈 토큰은 null 이다. */
class BearerTokenTest : BehaviorSpec({
    Given("Bearer 스킴") {
        Then("대소문자와 무관하게 토큰을 꺼내고 앞뒤 공백을 지운다") {
            extractBearerToken("Bearer abc") shouldBe "abc"
            extractBearerToken("bearer abc") shouldBe "abc"
            extractBearerToken("BEARER  abc ") shouldBe "abc"
        }
    }

    Given("Bearer 가 아니거나 토큰이 없는 헤더") {
        Then("null") {
            extractBearerToken(null).shouldBeNull()
            extractBearerToken("Basic dXNlcjpwYXNz").shouldBeNull()
            extractBearerToken("Bearer").shouldBeNull()
            extractBearerToken("Bearer    ").shouldBeNull()
            extractBearerToken("Bearerabc").shouldBeNull()
        }
    }
})