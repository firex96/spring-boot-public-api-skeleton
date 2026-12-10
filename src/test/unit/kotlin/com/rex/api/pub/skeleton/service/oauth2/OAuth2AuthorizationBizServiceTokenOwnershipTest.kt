package com.rex.api.pub.skeleton.service.oauth2

import com.rex.api.pub.skeleton.config.security.JwtProperties
import com.rex.api.pub.skeleton.dto.oauth2.OAuth2AccessTokenDto
import com.rex.api.pub.skeleton.dto.oauth2.OAuth2RefreshTokenDto
import com.rex.api.pub.skeleton.exception.oauth2.OAuth2Exception
import com.rex.api.pub.skeleton.persistence.jpa.service.oauth2.OAuth2TokenJpaEntityService
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.util.Date

/**
 * introspect·revoke 는 인증된 클라이언트에 발급된 토큰만 다룬다 —
 * 남의 토큰은 introspect 가 inactive(RFC 7662 §2.2), revoke 가 폐기 없이 `invalid_request`(RFC 7009 §2.1)다.
 */
class OAuth2AuthorizationBizServiceTokenOwnershipTest : BehaviorSpec({
    val secret = "unit-test-secret-key-for-oauth2-tokens-0123456789"
    val tokenEntityService = mockk<OAuth2TokenJpaEntityService>()
    val service =
        OAuth2AuthorizationBizService(
            oAuth2ClientBizService = mockk(),
            oAuth2TokenEntityService = tokenEntityService,
            userEntityService = mockk(),
            jwtProperties = JwtProperties(secret = secret),
            idTokenBizService = mockk(),
            sessionCacheBizService = mockk(),
        )

    fun jwt(jti: String): String =
        Jwts.builder().id(jti).issuedAt(Date()).expiration(Date.from(Instant.now().plusSeconds(600)))
            .signWith(Keys.hmacShaKeyFor(secret.toByteArray(StandardCharsets.UTF_8))).compact()

    fun access(jti: String, clientId: String) =
        OAuth2AccessTokenDto(
            id = 1, tokenId = jti, clientId = clientId, userId = null, scopes = "read", tokenType = "Bearer",
            issuedAt = LocalDateTime.now(), expiresAt = LocalDateTime.now().plusMinutes(10), isRevoked = false, revokedAt = null, refreshTokenId = null,
        )

    fun refresh(jti: String, clientId: String) =
        OAuth2RefreshTokenDto(
            id = 2, tokenId = jti, clientId = clientId, userId = null, scopes = "read",
            issuedAt = LocalDateTime.now(), expiresAt = LocalDateTime.now().plusDays(1), isRevoked = false, revokedAt = null,
        )

    beforeEach {
        clearMocks(tokenEntityService)
        every { tokenEntityService.getAccessToken(any()) } returns null
        every { tokenEntityService.getRefreshToken(any()) } returns null
        every { tokenEntityService.revokeAccessToken(any(), any()) } returns 1
        every { tokenEntityService.revokeRefreshToken(any(), any()) } returns 1
        every { tokenEntityService.revokeAccessTokensByRefreshTokenId(any(), any()) } returns 1
    }

    Given("TO-1 introspect — 다른 클라이언트의 활성 access") {
        Then("inactive") {
            every { tokenEntityService.getAccessToken("a1") } returns access("a1", "client-a")
            service.introspectToken(jwt("a1"), "client-b").active shouldBe false
        }
    }

    Given("TO-2 introspect — 다른 클라이언트의 활성 refresh") {
        Then("inactive") {
            every { tokenEntityService.getRefreshToken("r1") } returns refresh("r1", "client-a")
            service.introspectToken(jwt("r1"), "client-b").active shouldBe false
        }
    }

    Given("TO-3 introspect — 자기 활성 access") {
        Then("active, clientId 일치") {
            every { tokenEntityService.getAccessToken("a1") } returns access("a1", "client-a")
            val result = service.introspectToken(jwt("a1"), "client-a")
            result.active shouldBe true
            result.clientId shouldBe "client-a"
        }
    }

    Given("TO-4 revoke — 다른 클라이언트의 access") {
        Then("invalid_request, 폐기하지 않는다") {
            every { tokenEntityService.getAccessToken("a1") } returns access("a1", "client-a")
            shouldThrow<OAuth2Exception> { service.revokeToken(jwt("a1"), "client-b") }.error shouldBe OAuth2AuthorizationBizService.ERROR_INVALID_REQUEST
            verify(exactly = 0) { tokenEntityService.revokeAccessToken(any(), any()) }
        }
    }

    Given("TO-5 revoke — 다른 클라이언트의 refresh") {
        Then("invalid_request, 폐기하지 않는다") {
            every { tokenEntityService.getRefreshToken("r1") } returns refresh("r1", "client-a")
            shouldThrow<OAuth2Exception> { service.revokeToken(jwt("r1"), "client-b") }.error shouldBe OAuth2AuthorizationBizService.ERROR_INVALID_REQUEST
            verify(exactly = 0) { tokenEntityService.revokeRefreshToken(any(), any()) }
            verify(exactly = 0) { tokenEntityService.revokeAccessTokensByRefreshTokenId(any(), any()) }
        }
    }

    Given("TO-6 revoke — 자기 refresh") {
        Then("refresh 와 그것으로 발급된 access 를 폐기한다") {
            every { tokenEntityService.getRefreshToken("r1") } returns refresh("r1", "client-a")
            service.revokeToken(jwt("r1"), "client-a")
            verify(exactly = 1) { tokenEntityService.revokeRefreshToken("r1", any()) }
            verify(exactly = 1) { tokenEntityService.revokeAccessTokensByRefreshTokenId("r1", any()) }
        }
    }

    Given("TO-7 revoke — 알 수 없는 토큰") {
        Then("예외 없이 아무것도 폐기하지 않는다") {
            service.revokeToken(jwt("unknown"), "client-a")
            verify(exactly = 0) { tokenEntityService.revokeAccessToken(any(), any()) }
            verify(exactly = 0) { tokenEntityService.revokeRefreshToken(any(), any()) }
        }
    }
})