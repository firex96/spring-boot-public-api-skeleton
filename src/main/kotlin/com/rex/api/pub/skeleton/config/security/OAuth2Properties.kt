package com.rex.api.pub.skeleton.config.security

import com.rex.api.pub.skeleton.config.security.browser.BrowserSecurityPaths
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "oauth2")
data class OAuth2Properties(
    val naver: OAuth2ProviderProperties? = null,
    val kakao: OAuth2ProviderProperties? = null,
    val google: OAuth2ProviderProperties? = null,
    val redirectBaseUrl: String = "http://localhost:8080",
    /**
     * 소셜 로그인 결과(성공·오류)를 받는 페이지 — 성공은 이 값 그대로(인증 토큰 등 쿼리를 더하지 않는다), 오류는 `error`·`error_description`
     * 쿼리를 더한다. 이 서버와 같은 출처의 경로나 절대 URL — 페이지가 세션 쿠키로 `POST /auth/session/token` 을 부르기 때문이다.
     * 경로(`/` 로 시작)로 주면 `SecurityConfiguration` 이 그 경로를 브라우저 체인에 넣고 허용한다 — 페이지에 세션 CSRF 토큰이 실린다.
     */
    val socialCallbackPageUrl: String = BrowserSecurityPaths.DEMO_CALLBACK,
)