package com.rex.api.pub.skeleton.config.security

private const val BEARER_PREFIX = "Bearer "

/** `Authorization` 헤더 값에서 Bearer 토큰을 꺼낸다 — 스킴은 대소문자를 구분하지 않는다(RFC 9110 §11.1). 스킴이 다르거나 토큰이 비면 null. */
fun extractBearerToken(authorization: String?): String? =
    authorization
        ?.takeIf { it.startsWith(BEARER_PREFIX, ignoreCase = true) }
        ?.substring(BEARER_PREFIX.length)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }