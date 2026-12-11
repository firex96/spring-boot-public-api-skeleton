package com.rex.api.pub.skeleton.auth

import com.rex.api.pub.skeleton.config.TestcontainersConfiguration
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

/**
 * BCrypt 72바이트 제한이 HTTP 경계에서 클라이언트 오류로 드러나는지 — 실제 보안 설정·DB·Redis(로그인 보호·세션 캐시).
 * 가입·변경은 400(500 이 아니다), 로그인은 저장된 72바이트 값 뒤에 문자를 붙여도 401 이다.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@AutoConfigureMockMvc
@ContextConfiguration(initializers = [TestcontainersConfiguration.Initializer::class])
class PasswordByteLengthIntegrationTest(
    private val mockMvc: MockMvc,
) : BehaviorSpec({
    val json = JsonMapper.builder().build()

    fun newLoginId() = "pwbytes_${UUID.randomUUID().toString().take(8)}"

    fun signup(loginId: String, password: String) =
        mockMvc.post("/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = json.writeValueAsString(mapOf("loginId" to loginId, "password" to password))
        }.andReturn().response

    fun login(loginId: String, password: String) =
        mockMvc.post("/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = json.writeValueAsString(mapOf("loginId" to loginId, "password" to password))
        }.andReturn().response

    Given("가입") {
        Then("ASCII 72바이트·한글 24자는 201, 73바이트·한글 25자는 400 NOT_VALID_ERROR") {
            signup(newLoginId(), "a".repeat(72)).status shouldBe 201
            signup(newLoginId(), "가".repeat(24)).status shouldBe 201
            listOf("a".repeat(73), "가".repeat(25)).forEach { password ->
                val response = signup(newLoginId(), password)
                response.status shouldBe 400
                json.readTree(response.contentAsString)["code"].asString() shouldBe "NOT_VALID_ERROR"
            }
        }
    }

    Given("72바이트 비밀번호로 가입한 계정") {
        val loginId = newLoginId()
        val password = "a".repeat(72)
        signup(loginId, password).status shouldBe 201

        Then("그 값 그대로는 로그인되고, 뒤에 한 문자를 붙이면 401 이다(잘림 일치 금지)") {
            login(loginId, password).status shouldBe 200
            login(loginId, password + "b").status shouldBe 401
        }

        Then("새 비밀번호가 73바이트면 변경은 400 이고 기존 비밀번호로 계속 로그인된다") {
            val token = json.readTree(login(loginId, password).contentAsString)["accessToken"].asString()
            val response =
                mockMvc.post("/auth/password/change") {
                    contentType = MediaType.APPLICATION_JSON
                    header("Authorization", "Bearer $token")
                    content = json.writeValueAsString(mapOf("currentPassword" to password, "newPassword" to "b".repeat(73)))
                }.andReturn().response
            response.status shouldBe 400
            json.readTree(response.contentAsString)["code"].asString() shouldBe "NOT_VALID_ERROR"
            login(loginId, password).status shouldBe 200
        }
    }
})