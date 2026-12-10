package com.rex.api.pub.skeleton.persistence

import com.rex.api.pub.skeleton.config.IntegrationTestConfiguration
import com.rex.api.pub.skeleton.config.TestcontainersConfiguration
import com.rex.api.pub.skeleton.dto.audit.AuditLogDto
import com.rex.api.pub.skeleton.enums.auth.AuditEventType
import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.audit.AuditLogJpaEntity
import com.rex.api.pub.skeleton.persistence.jpa.repository.auth.audit.AuditLogJpaRepository
import com.rex.api.pub.skeleton.persistence.jpa.service.auth.audit.AuditLogJpaEntityService
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration

/**
 * 감사 로그 저장은 입력 문자열 길이 때문에 실패하지 않는다 — 길이 제한 컬럼은 저장 직전에 DDL 길이로 잘린다.
 *
 * 실제 MySQL(Testcontainers)에 저장해 VARCHAR 초과 오류가 나지 않는지, 저장값이 앞부분 접두사인지 본다.
 * 클래스 레벨 `@Transactional` 을 두지 않는다 — 서비스가 실제로 커밋한 행을 다시 읽는다. 만든 행은 `afterSpec` 에서 지운다.
 *
 * ```bash
 * ./gradlew integrationTest --tests "*.persistence.AuditLogLengthIntegrationTest"
 * ```
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@Import(IntegrationTestConfiguration::class, TestcontainersConfiguration::class)
@ContextConfiguration(initializers = [TestcontainersConfiguration.Initializer::class])
class AuditLogLengthIntegrationTest(
    private val auditLogEntityService: AuditLogJpaEntityService,
    private val auditLogRepository: AuditLogJpaRepository,
) : BehaviorSpec() {

    init {
        val createdIds = mutableListOf<Long>()

        val base = AuditLogDto(eventType = AuditEventType.LOGIN_FAILURE, eventCategory = "AUTH")

        fun saveAndReload(dto: AuditLogDto): AuditLogJpaEntity {
            val saved = auditLogEntityService.create(dto)
            createdIds += saved.id
            return auditLogRepository.findById(saved.id).orElseThrow()
        }

        val cases =
            listOf(
                LengthCase("eventCategory", 50, { base.copy(eventCategory = it) }, { it.eventCategory }),
                LengthCase("username", 100, { base.copy(username = it) }, { it.username }),
                LengthCase("ipAddress", 45, { base.copy(ipAddress = it) }, { it.ipAddress }),
                LengthCase("userAgent", 500, { base.copy(userAgent = it) }, { it.userAgent }),
                LengthCase("resourceType", 50, { base.copy(resourceType = it) }, { it.resourceType }),
                LengthCase("resourceId", 100, { base.copy(resourceId = it) }, { it.resourceId }),
                LengthCase("action", 50, { base.copy(action = it) }, { it.action }),
                LengthCase("description", 1000, { base.copy(description = it) }, { it.description }),
                LengthCase("failureReason", 500, { base.copy(failureReason = it) }, { it.failureReason }),
                LengthCase("sessionId", 64, { base.copy(sessionId = it) }, { it.sessionId }),
                LengthCase("clientId", 64, { base.copy(clientId = it) }, { it.clientId }),
            )

        Given("AL-1 길이 제한 필드에 상한 + 1 길이 문자열") {
            cases.forEach { (name, length, dtoOf, storedOf) ->
                Then("$name 은 앞 $length 자로 저장된다") {
                    val input = (1..length + 1).joinToString("") { (it % 10).toString() }
                    storedOf(saveAndReload(dtoOf(input))) shouldBe input.take(length)
                }
            }
        }

        Given("AL-2 userAgent 의 500번째 코드 유닛이 서로게이트 쌍의 앞쪽 반") {
            Then("그 글자를 버리고 499자로 저장한다") {
                val input = "a".repeat(499) + "😀" + "tail"
                val stored = saveAndReload(base.copy(userAgent = input)).userAgent
                stored shouldBe "a".repeat(499)
            }
        }

        Given("AL-3 모든 필드가 상한 이하") {
            Then("그대로 저장한다") {
                val stored = saveAndReload(base.copy(username = "kim", userAgent = "Mozilla/5.0", failureReason = "비밀번호 불일치"))
                stored.username shouldBe "kim"
                stored.userAgent shouldBe "Mozilla/5.0"
                stored.failureReason shouldBe "비밀번호 불일치"
            }
        }

        afterSpec {
            auditLogRepository.deleteAllById(createdIds)
        }
    }

    /** 길이 제한 필드 하나 — 그 필드만 채운 DTO 를 만드는 함수와 저장된 값을 읽는 함수. */
    private data class LengthCase(
        val name: String,
        val length: Int,
        val dtoOf: (String) -> AuditLogDto,
        val storedOf: (AuditLogJpaEntity) -> String?,
    )
}