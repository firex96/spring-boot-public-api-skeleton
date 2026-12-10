package com.rex.api.pub.skeleton.service.auth

import com.rex.api.pub.skeleton.client.social.SocialOAuth2Client
import com.rex.api.pub.skeleton.dto.auth.IssuedSessionDto
import com.rex.api.pub.skeleton.dto.auth.LoginOutcomeDto
import com.rex.api.pub.skeleton.dto.auth.OAuth2TokenResponse
import com.rex.api.pub.skeleton.dto.auth.SocialUserInfo
import com.rex.api.pub.skeleton.dto.auth.TokenResponseDto
import com.rex.api.pub.skeleton.dto.auth.UserDto
import com.rex.api.pub.skeleton.dto.auth.UserSocialAccountDto
import com.rex.api.pub.skeleton.enums.ErrorCode
import com.rex.api.pub.skeleton.enums.auth.MfaOrigin
import com.rex.api.pub.skeleton.enums.auth.SocialProvider
import com.rex.api.pub.skeleton.enums.auth.UserStatus
import com.rex.api.pub.skeleton.exception.auth.AccountLockedException
import com.rex.api.pub.skeleton.exception.auth.AuthenticationException
import com.rex.api.pub.skeleton.exception.auth.ForbiddenException
import com.rex.api.pub.skeleton.exception.auth.SocialAccountNotLinkedException
import com.rex.api.pub.skeleton.persistence.jpa.service.auth.UserJpaEntityService
import com.rex.api.pub.skeleton.persistence.jpa.service.auth.UserSocialAccountJpaEntityService
import com.rex.api.pub.skeleton.service.audit.AuditBizService
import com.rex.api.pub.skeleton.service.mfa.MfaChallengeBizService
import com.rex.api.pub.skeleton.service.security.LoginAttemptBizService
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDateTime

/**
 * 소셜 로그인도 로그인 보호(차단 IP·계정 잠금)를 집행한다 — 예전에는 잠긴 계정이 소셜로는 그대로 로그인됐다.
 *
 * 소셜 검증 실패는 비밀번호 추측이 아니므로 실패 카운터를 올리지 않는다(SP-3).
 */
class SocialAuthBizServiceLoginProtectionTest : BehaviorSpec({
    val client = mockk<SocialOAuth2Client>()
    val userEntityService = mockk<UserJpaEntityService>(relaxUnitFun = true)
    val userSocialAccountEntityService = mockk<UserSocialAccountJpaEntityService>(relaxUnitFun = true)
    val loginAttemptBizService = mockk<LoginAttemptBizService>(relaxUnitFun = true)
    val auditBizService = mockk<AuditBizService>(relaxUnitFun = true)
    val mfaChallengeBizService = mockk<MfaChallengeBizService>()
    val service =
        SocialAuthBizService(
            listOf(client),
            userEntityService,
            userSocialAccountEntityService,
            loginAttemptBizService,
            mfaChallengeBizService,
            auditBizService,
        )

    val ip = "203.0.113.10"
    val now = LocalDateTime.now()
    val user =
        UserDto(
            id = 7L, loginId = "user1", passwordHash = null, email = null, phone = null, name = "이름", nickname = "별명", profileImage = "p",
            status = UserStatus.ACTIVE, lastLoginAt = null, createdAt = now, updatedAt = now,
        )

    beforeContainer {
        clearAllMocks()
        every { client.provider } returns SocialProvider.GOOGLE
        every { client.getAccessToken("code", null) } returns OAuth2TokenResponse(accessToken = "provider-token")
        every { client.getUserInfo("provider-token") } returns
            SocialUserInfo(provider = SocialProvider.GOOGLE, providerId = "g-1", email = null, name = null, profileImage = null)
        every { userSocialAccountEntityService.getByProviderAndProviderId("GOOGLE", "g-1") } returns
            UserSocialAccountDto(
                id = 1L, userId = 7L, provider = "GOOGLE", providerId = "g-1", email = null, name = null, profileImage = null,
                accessToken = null, refreshToken = null, tokenExpiresAt = null, createdAt = now, updatedAt = now,
            )
        every { userEntityService.getUserById(7L) } returns user
        every { loginAttemptBizService.isIpBlocked(any()) } returns false
        every { loginAttemptBizService.isUserLocked(any()) } returns false
        every { loginAttemptBizService.accountLockedException(any()) } answers {
            AccountLockedException("계정이 잠겼습니다. ${loginAttemptBizService.getRemainingLockTime(firstArg())}초 후 다시 시도하세요")
        }
        every { mfaChallengeBizService.afterFirstFactor(user, any(), SocialProvider.GOOGLE, any(), any(), any()) } returns
            LoginOutcomeDto.Tokens(IssuedSessionDto("session-1", TokenResponseDto(accessToken = "a", refreshToken = "r", expiresIn = 3600L)))
    }

    Given("SP-1 차단된 IP") {
        every { loginAttemptBizService.isIpBlocked(ip) } returns true

        Then("ForbiddenException — 세션을 만들지 않고 실패 감사를 남긴다") {
            shouldThrow<ForbiddenException> { service.socialLogin(SocialProvider.GOOGLE, "code", null, "WEB", "agent", ip, MfaOrigin.API_SOCIAL) }
            verify(exactly = 0) { mfaChallengeBizService.afterFirstFactor(any(), any(), any(), any(), any(), any()) }
            verify(exactly = 1) { auditBizService.logSocialLoginFailure("GOOGLE", "g-1", ip, "agent", "차단된 IP") }
        }
    }

    Given("SP-2 잠긴 계정") {
        every { loginAttemptBizService.isUserLocked("user1") } returns true
        every { loginAttemptBizService.getRemainingLockTime("user1") } returns 600L

        Then("AccountLockedException — 세션을 만들지 않는다") {
            shouldThrow<AccountLockedException> { service.socialLogin(SocialProvider.GOOGLE, "code", null, "WEB", "agent", ip, MfaOrigin.API_SOCIAL) }
            verify(exactly = 0) { mfaChallengeBizService.afterFirstFactor(any(), any(), any(), any(), any(), any()) }
            verify(exactly = 1) { auditBizService.logSocialLoginFailure("GOOGLE", "g-1", ip, "agent", "잠긴 계정") }
        }
    }

    Given("SP-3 잠기지 않은 계정") {
        Then("소셜 출처로 관문에 넘긴다 — 로그인 실패 카운터는 올리지 않는다") {
            service.socialLogin(
                SocialProvider.GOOGLE,
                "code",
                null,
                "WEB",
                "agent",
                ip,
                MfaOrigin.API_SOCIAL,
            ).shouldBeInstanceOf<LoginOutcomeDto.Tokens>().session.tokens.accessToken shouldBe
                "a"
            verify(exactly = 1) { mfaChallengeBizService.afterFirstFactor(user, MfaOrigin.API_SOCIAL, SocialProvider.GOOGLE, "WEB", "agent", ip) }
            verify(exactly = 0) { loginAttemptBizService.recordFailedAttempt(any(), any()) }
        }
    }

    Given("SP-4 IP 를 모르는 요청") {
        Then("IP 차단 조회 없이 잠금만 본다") {
            service.socialLogin(SocialProvider.GOOGLE, "code", null, "WEB", "agent", null, MfaOrigin.API_SOCIAL)
            verify(exactly = 0) { loginAttemptBizService.isIpBlocked(any()) }
            verify(exactly = 1) { loginAttemptBizService.isUserLocked("user1") }
        }
    }

    Given("SP-5 공급자 토큰 획득 실패") {
        val upstream = IllegalStateException("upstream detail https://internal.example")
        every { client.getAccessToken("code", null) } throws upstream

        Then("하위 예외 메시지 없이 고정 문장으로 실패하고 원인은 cause 에 남는다") {
            val exception =
                shouldThrow<AuthenticationException> { service.socialLogin(SocialProvider.GOOGLE, "code", null, "WEB", "agent", ip, MfaOrigin.API_SOCIAL) }
            exception.message shouldBe "소셜 인증에 실패했습니다."
            exception.cause shouldBe upstream
        }
    }

    Given("SP-6 연동되지 않은 소셜 계정") {
        every { userSocialAccountEntityService.getByProviderAndProviderId("GOOGLE", "g-1") } returns null

        Then("SocialAccountNotLinkedException(401 UNAUTHORIZED_ERROR) — 세션을 만들지 않고 실패 감사를 남긴다") {
            val exception =
                shouldThrow<SocialAccountNotLinkedException> { service.socialLogin(SocialProvider.GOOGLE, "code", null, "WEB", "agent", ip, MfaOrigin.API_SOCIAL) }
            exception.errorCode shouldBe ErrorCode.UNAUTHORIZED_ERROR
            verify(exactly = 0) { mfaChallengeBizService.afterFirstFactor(any(), any(), any(), any(), any(), any()) }
            verify(exactly = 1) { auditBizService.logSocialLoginFailure("GOOGLE", "g-1", ip, "agent", "연동되지 않은 소셜 계정") }
        }
    }
})