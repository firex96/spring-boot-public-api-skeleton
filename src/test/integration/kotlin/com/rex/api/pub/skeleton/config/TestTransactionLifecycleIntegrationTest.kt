package com.rex.api.pub.skeleton.config

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.transaction.TestTransaction
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * 통합 스펙의 테스트 트랜잭션은 최상위 컨테이너(`Given`·`Context`) 단위로 걸린다 — `KotestIntegrationProjectConfig` 의
 * `SpringExtension(SpringTestLifecycleMode.Root)` 가 정한다. `Given` 본문의 쓰기(같은 매니저에 참여)도 롤백되는지 실제 행으로 확인한다.
 *
 * ```bash
 * ./gradlew integrationTest --tests "*.config.TestTransactionLifecycleIntegrationTest"
 * ```
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@Import(IntegrationTestConfiguration::class, TestcontainersConfiguration::class)
@ContextConfiguration(initializers = [TestcontainersConfiguration.Initializer::class])
@Transactional(transactionManager = "mainTransactionManager")
class TestTransactionLifecycleIntegrationTest(
    @param:Qualifier("mainJdbcTemplate") private val mainJdbcTemplate: JdbcTemplate,
) : BehaviorSpec() {
    init {
        val marker = "tx-lifecycle-${UUID.randomUUID()}"

        fun countOf(value: String): Int =
            mainJdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test WHERE JSON_UNQUOTE(JSON_EXTRACT(json, '$.marker')) = ?",
                Int::class.java,
                value,
            ) ?: 0

        Given("최상위 컨테이너") {
            TestTransaction.isActive() shouldBe true
            TestTransaction.isFlaggedForRollback() shouldBe true
            mainJdbcTemplate.update("INSERT INTO test (json) VALUES (JSON_OBJECT('marker', ?))", marker)

            Then("말단도 같은 테스트 트랜잭션이라 Given 에서 쓴 행이 보인다") {
                TestTransaction.isActive() shouldBe true
                countOf(marker) shouldBe 1
            }
        }

        // 스펙이 끝난 뒤 — 테스트 트랜잭션 밖에서 Given 의 쓰기가 롤백됐는지 본다
        afterSpec {
            countOf(marker) shouldBe 0
        }
    }
}