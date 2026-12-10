package com.rex.api.pub.skeleton.util

import com.rex.api.pub.skeleton.enums.ErrorCode
import com.rex.api.pub.skeleton.exception.CodedException
import org.springframework.security.crypto.password.PasswordEncoder

/** BCrypt 가 다루는 비밀번호 최대 길이(UTF-8 바이트) — 넘으면 인코딩은 예외, 비교는 뒤를 버린다. */
const val BCRYPT_MAX_PASSWORD_BYTES = 72

private fun String.utf8Size(): Int = toByteArray(Charsets.UTF_8).size

/** 사용자 비밀번호 인코딩 — 72바이트를 넘으면 클라이언트 입력 오류(400)다(JDK 예외로 500 이 되지 않게). */
fun PasswordEncoder.encodeUserPassword(raw: String): String {
    if (raw.utf8Size() > BCRYPT_MAX_PASSWORD_BYTES) {
        throw CodedException(ErrorCode.NOT_VALID_ERROR, "비밀번호는 UTF-8 기준 ${BCRYPT_MAX_PASSWORD_BYTES}바이트 이하여야 합니다")
    }
    return encode(raw) ?: throw IllegalStateException("PasswordEncoder 가 null 을 반환했다")
}

/**
 * 비밀번호·시크릿 비교 — 72바이트를 넘는 입력은 비교하지 않고 불일치다. BCrypt 는 비교 때 길이를 보지 않고 72바이트 뒤를 버려,
 * 저장된 72바이트 값 뒤에 문자를 붙인 입력도 일치시킨다. 해시가 없으면(소셜 전용 계정) 불일치다.
 */
fun PasswordEncoder.matchesUserPassword(raw: String, hash: String?): Boolean =
    !hash.isNullOrEmpty() && raw.utf8Size() <= BCRYPT_MAX_PASSWORD_BYTES && matches(raw, hash)