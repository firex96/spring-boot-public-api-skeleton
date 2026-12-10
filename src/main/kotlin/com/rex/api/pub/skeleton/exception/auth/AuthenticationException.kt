package com.rex.api.pub.skeleton.exception.auth

import com.rex.api.pub.skeleton.enums.ErrorCode

/** 인증 실패 — 401 `UNAUTHORIZED_ERROR`. 응답이 같고 원인만 구분해야 하는 경우를 위해 하위 타입을 둘 수 있다([SocialAccountNotLinkedException]). */
open class AuthenticationException(
    message: String,
    cause: Throwable? = null,
) : AuthException(ErrorCode.UNAUTHORIZED_ERROR, message, cause)