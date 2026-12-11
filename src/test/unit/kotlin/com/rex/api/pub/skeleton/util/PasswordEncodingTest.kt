package com.rex.api.pub.skeleton.util

import com.rex.api.pub.skeleton.exception.CodedException
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import io.mockk.verify
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

/** BCrypt 72바이트 경계 — 인코딩은 넘으면 400 업무 예외, 비교는 넘으면 비교 없이 불일치. */
class PasswordEncodingTest : BehaviorSpec({
    val encoder = BCryptPasswordEncoder(4)

    Given("인코딩") {
        Then("ASCII 72바이트·한글 24자(72바이트)는 인코딩하고, 73바이트·한글 25자는 CodedException") {
            shouldNotThrowAny { encoder.encodeUserPassword("a".repeat(72)) }
            shouldNotThrowAny { encoder.encodeUserPassword("가".repeat(24)) }
            shouldThrow<CodedException> { encoder.encodeUserPassword("a".repeat(73)) }
            shouldThrow<CodedException> { encoder.encodeUserPassword("가".repeat(25)) }
        }
    }

    Given("비교") {
        val stored = encoder.encode("a".repeat(72))

        Then("72바이트 그대로는 일치, 뒤에 한 문자를 붙이면 불일치(잘림 일치 금지)") {
            encoder.matchesUserPassword("a".repeat(72), stored) shouldBe true
            encoder.matchesUserPassword("a".repeat(72) + "b", stored) shouldBe false
        }

        Then("72바이트를 넘는 입력은 PasswordEncoder.matches 를 부르지 않는다, 해시가 없거나 비면 불일치") {
            val spy = mockk<PasswordEncoder>(relaxed = true)
            spy.matchesUserPassword("a".repeat(73), "hash") shouldBe false
            spy.matchesUserPassword("a", null) shouldBe false
            spy.matchesUserPassword("a", "") shouldBe false
            verify(exactly = 0) { spy.matches(any(), any()) }
        }
    }
})