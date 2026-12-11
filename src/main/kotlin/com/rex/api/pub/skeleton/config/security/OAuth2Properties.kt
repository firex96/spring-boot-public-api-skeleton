package com.rex.api.pub.skeleton.config.security

import com.rex.api.pub.skeleton.config.security.browser.BrowserSecurityPaths
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI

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
     * 이 서버가 렌더링하는 페이지는 경로(`/app/…`)로 주고 그 핸들러에 `@SocialCallbackPage` 를 붙인다 — 표시 없는 핸들러·Actuator 와 겹치면
     * 기동하지 않는다(`SocialCallbackPageGuard`). 절대 URL 은 다른 서버가 렌더링하는 페이지로 보고 브라우저 체인에 넣지 않는다.
     */
    val socialCallbackPageUrl: String = BrowserSecurityPaths.DEMO_CALLBACK,
) {
    init {
        validateSocialCallbackPageUrl(socialCallbackPageUrl)
    }

    /** 결과 페이지가 이 서버 경로면 그 경로(쿼리·fragment 제외), 절대 URL 이면 null — 보안 체인과 `SocialCallbackPageGuard` 가 같은 값을 쓴다. */
    val socialCallbackPagePath: String?
        get() = serverPathOf(socialCallbackPageUrl)

    companion object {
        private val PATTERN_CHARACTERS = Regex("[*{}]")

        /** `/` 하나로 시작하는 이 서버 경로면 그 path(쿼리·fragment 제외), 아니면 null. */
        fun serverPathOf(url: String): String? =
            url.takeIf { it.startsWith("/") && !it.startsWith("//") && '\\' !in it }?.let { UriComponentsBuilder.fromUriString(it).build().path }

        /** 형식 검증 — 어기면 기동 실패. 비어 있지 않고 공백·역슬래시가 없으며, http(s) 절대 URL 이거나 `/` 하나로 시작하는 이 서버 경로(`..`·와일드카드 없음). */
        private fun validateSocialCallbackPageUrl(url: String) {
            require(url.isNotBlank() && url.none { it.isWhitespace() }) { "oauth2.social-callback-page-url 이 비었거나 공백을 담고 있다: '$url'" }
            // 브라우저는 \ 를 / 로 바꿔 읽기도 한다 — `/\evil.com` 이 프로토콜 상대 URL 이 된다
            require('\\' !in url) { "oauth2.social-callback-page-url 에 \\ 를 쓰지 않는다: $url" }
            if (url.startsWith("http://") || url.startsWith("https://")) {
                val host = runCatching { URI(url).host }.getOrNull()
                require(!host.isNullOrBlank()) { "oauth2.social-callback-page-url 절대 URL 의 호스트를 읽을 수 없다: $url" }
                return
            }
            val path =
                requireNotNull(serverPathOf(url)) { "oauth2.social-callback-page-url 은 http(s) 절대 URL 이거나 / 하나로 시작하는 경로다: $url" }
            require(path.split('/').none { it == ".." }) { "oauth2.social-callback-page-url 경로에 .. 를 쓰지 않는다: $url" }
            require(!PATTERN_CHARACTERS.containsMatchIn(path)) { "oauth2.social-callback-page-url 경로에 * · { · } 를 쓰지 않는다: $url" }
        }
    }
}