package com.rex.api.pub.skeleton.config.security

import com.rex.api.pub.skeleton.config.IntegrationTestConfiguration
import com.rex.api.pub.skeleton.config.TestcontainersConfiguration
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

/**
 * `oauth2.social-callback-page-url` 을 이 서버의 다른 경로로 바꾸면 그 경로가 브라우저 체인(세션·CSRF)에서 허용된다 — 파생 프로젝트가
 * 보안 설정을 따로 고치지 않아도 결과 페이지가 세션 CSRF 토큰을 받아 `POST /auth/session/token` 을 부를 수 있다.
 *
 * 실제 `SecurityConfiguration` 을 쓰려고 `test` 프로필을 켜지 않는다(`TestSecurityConfiguration` 은 `test` 프로필 전용).
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@AutoConfigureMockMvc
@Import(IntegrationTestConfiguration::class, TestcontainersConfiguration::class)
@ContextConfiguration(initializers = [TestcontainersConfiguration.Initializer::class])
@TestPropertySource(properties = ["oauth2.social-callback-page-url=/app/social/done?lang=ko#result"])
class SocialCallbackPageSecurityChainIntegrationTest(
    private val mockMvc: MockMvc,
    private val guard: SocialCallbackPageGuard,
) : BehaviorSpec({
    Given("oauth2.social-callback-page-url=/app/social/done?lang=ko#result") {
        When("로그인 전 브라우저가 그 경로를 GET 하면") {
            val result = mockMvc.get("/app/social/done").andReturn()

            Then("브라우저 체인이 허용한다 — 인증 오류가 아니라 핸들러가 없어 404 이고, 요청에 세션 CSRF 토큰이 있다") {
                result.response.status shouldBe 404
                result.request.getAttribute(CsrfToken::class.java.name).shouldNotBeNull()
            }
        }
    }

    Given("SocialCallbackPageGuard — 결과 페이지가 아닌 경로와의 겹침") {
        Then("API·보호 화면·Actuator 와 겹치면 위반이다") {
            listOf("/products/1", "/oauth2/consent", "/auth/session/token", "/actuator", "/actuator/env").forEach { path ->
                guard.violations(path).shouldNotBeEmpty()
            }
        }

        Then("@SocialCallbackPage 핸들러·핸들러 없는 경로·절대 URL 은 위반이 아니다") {
            listOf("/demo/auth/callback", "/app/social/done", "https://app.example.com/cb").forEach { path ->
                guard.violations(path).shouldBeEmpty()
            }
        }
    }
})