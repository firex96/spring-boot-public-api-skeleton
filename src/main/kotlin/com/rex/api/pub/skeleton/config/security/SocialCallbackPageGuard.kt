package com.rex.api.pub.skeleton.config.security

import com.rex.api.pub.skeleton.annotation.SocialCallbackPage
import org.springframework.beans.factory.SmartInitializingSingleton
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.server.PathContainer
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping

/**
 * 소셜 결과 페이지 설정(`oauth2.social-callback-page-url`)이 결과 페이지가 아닌 경로를 브라우저 체인 `permitAll` 로 열지 않게 기동 전에 막는다.
 *
 * 매핑이 등록된 뒤, 웹 서버가 시작되기 전(`SmartInitializingSingleton`)에 돈다 — 잘못된 설정으로 요청을 받는 틈이 없다.
 */
@Component
class SocialCallbackPageGuard(
    private val oAuth2Properties: OAuth2Properties,
    @param:Qualifier("requestMappingHandlerMapping") private val handlerMapping: RequestMappingHandlerMapping,
    @param:Value("\${management.endpoints.web.base-path:/actuator}") private val actuatorBasePath: String,
) : SmartInitializingSingleton {
    override fun afterSingletonsInstantiated() {
        val violations = violations(oAuth2Properties.socialCallbackPageUrl)
        check(violations.isEmpty()) {
            "oauth2.social-callback-page-url 이 결과 페이지가 아닌 경로와 겹친다 — 결과 페이지 핸들러에 @SocialCallbackPage 를 붙이거나 다른 경로를 쓴다: $violations"
        }
    }

    /**
     * 설정값이 이 서버 경로일 때 겹치는 위반 — `@SocialCallbackPage` 없는 핸들러의 매핑 패턴, Actuator 경로. 절대 URL 이거나 겹치는 것이 없으면 빈 목록.
     */
    fun violations(url: String): List<String> {
        val path = OAuth2Properties.serverPathOf(url) ?: return emptyList()
        val pathContainer = PathContainer.parsePath(path)
        val handlerViolations =
            handlerMapping.handlerMethods
                .filter { (info, handler) ->
                    !handler.hasMethodAnnotation(SocialCallbackPage::class.java) &&
                        info.pathPatternsCondition?.patterns.orEmpty().any { it.matches(pathContainer) }
                }.map { (info, handler) -> "$info → ${handler.beanType.simpleName}.${handler.method.name}" }
        val actuator = actuatorBasePath.trimEnd('/')
        val actuatorViolation = if (path == actuator || path.startsWith("$actuator/")) listOf("Actuator $actuator") else emptyList()
        return handlerViolations + actuatorViolation
    }
}