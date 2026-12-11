package com.rex.api.pub.skeleton.config.security

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

/** `oauth2.social-callback-page-url` 형식 검증 — 잘못된 값은 기동(바인딩) 단계에서 실패한다. */
class OAuth2PropertiesTest : BehaviorSpec({
    Given("허용하는 결과 페이지") {
        Then("기본값·쿼리와 fragment 가 있는 경로·http(s) 절대 URL 은 통과한다") {
            listOf("/demo/auth/callback", "/app/social/done?x=1#y", "https://app.example.com/cb").forEach { url ->
                shouldNotThrowAny { OAuth2Properties(socialCallbackPageUrl = url) }
            }
        }
    }

    Given("거부하는 결과 페이지") {
        Then("빈 값·공백·역슬래시·프로토콜 상대 URL·상대 경로·.. ·와일드카드·호스트 없는 절대 URL 은 IllegalArgumentException") {
            val rejected =
                listOf(
                    "",
                    "   ",
                    "//evil.example.com/cb",
                    "/\\evil.example.com/cb",
                    "https://app.example.com\\@evil.example.com/cb",
                    "callback",
                    "/app/../oauth2/consent",
                    "/app/*",
                    "/app/{id}",
                    "https://[invalid",
                    "https:///cb",
                    "/app/done ",
                )
            rejected.forEach { url -> shouldThrow<IllegalArgumentException> { OAuth2Properties(socialCallbackPageUrl = url) } }
        }

        Then("역슬래시가 든 값은 이 서버 경로가 아니다 — 가드 등 serverPathOf 를 직접 부르는 경로도 같은 판정") {
            OAuth2Properties.serverPathOf("/\\evil.example.com/cb") shouldBe null
            OAuth2Properties.serverPathOf("/demo/auth/callback") shouldBe "/demo/auth/callback"
        }
    }
})