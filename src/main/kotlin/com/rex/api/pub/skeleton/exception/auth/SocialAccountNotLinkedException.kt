package com.rex.api.pub.skeleton.exception.auth

/**
 * 소셜 로그인했지만 그 소셜 계정이 어떤 사용자에도 연동돼 있지 않다 — 401 `UNAUTHORIZED_ERROR` (응답은 [AuthenticationException] 과 같다).
 * 브라우저 콜백이 이 원인만 따로 안내한다. [AuthenticationException] 을 상속해야 `SocialAuthBizService.socialLogin` 의 `noRollbackFor` 가 적용돼 실패 감사가 커밋된다.
 */
class SocialAccountNotLinkedException : AuthenticationException(MESSAGE) {
    companion object {
        /** JSON 로그인의 `reason` 과 브라우저 콜백의 `error_description` 이 같은 문장을 쓴다. */
        const val MESSAGE = "연동되지 않은 소셜 계정입니다. 먼저 계정에 소셜 로그인을 연동해주세요."
    }
}