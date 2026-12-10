package com.rex.api.pub.skeleton.controller.auth

import com.ninjasquad.springmockk.MockkBean
import com.rex.api.pub.skeleton.config.security.browser.BrowserSessionAuthenticator
import com.rex.api.pub.skeleton.config.security.browser.MfaPendingTokenStore
import com.rex.api.pub.skeleton.enums.auth.SocialProvider
import com.rex.api.pub.skeleton.service.mapping.SocialAuthMappingService
import com.rex.api.pub.skeleton.support.ControllerTestConfiguration
import com.rex.api.pub.skeleton.util.ClientIpResolver
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

/**
 * 소셜 로그인 결과 페이지는 `oauth2.social-callback-page-url` 이다 — 데모를 지운 파생 프로젝트가 컨트롤러를 고치지 않고 자기 화면으로 보낸다.
 *
 * 기본값(`/demo/auth/callback`)은 `SocialAuthControllerTest` 가, 성공·2차 인증 완료 이동은 `SocialBrowserLoginIntegrationTest` 가 본다.
 */
@WebMvcTest(controllers = [SocialAuthController::class])
@AutoConfigureMockMvc(addFilters = false)
@Import(ControllerTestConfiguration::class)
@TestPropertySource(properties = ["oauth2.social-callback-page-url=/app/social/done?lang=ko#result"])
class SocialAuthCallbackPageUrlTest(
    private val mockMvc: MockMvc,
) : BehaviorSpec() {
    @MockkBean
    lateinit var socialAuthMappingService: SocialAuthMappingService

    @MockkBean
    lateinit var clientIpResolver: ClientIpResolver

    @MockkBean
    lateinit var browserSessionAuthenticator: BrowserSessionAuthenticator

    @MockkBean(relaxUnitFun = true)
    lateinit var mfaPendingTokenStore: MfaPendingTokenStore

    init {
        Given("oauth2.social-callback-page-url=/app/social/done?lang=ko#result — 기존 쿼리·fragment 가 있는 설정") {
            When("state 가 이 브라우저 세션에서 발급한 값이 아니면") {
                every { socialAuthMappingService.consumeState(SocialProvider.GOOGLE, any(), "forged") } returns false

                Then("설정한 페이지로 invalid_state 를 보낸다 — 기존 쿼리 뒤에 더하고 fragment 는 끝에 둔다") {
                    mockMvc.get("/auth/oauth2/google/callback") {
                        param("code", "provider-code")
                        param("state", "forged")
                    }.andExpect {
                        status { isFound() }
                        header {
                            string("Location", "/app/social/done?lang=ko&error=invalid_state&error_description=State+does+not+match+this+browser+session#result")
                        }
                    }
                }
            }
        }
    }
}