package com.rex.api.pub.skeleton.persistence.jdbc.auth

import com.rex.api.pub.skeleton.config.IntegrationTestConfiguration
import com.rex.api.pub.skeleton.config.TestcontainersConfiguration
import com.rex.api.pub.skeleton.persistence.jdbc.repository.auth.PermissionJdbcRepository
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * PermissionJdbcRepository 를 실제 MySQL(Testcontainers, `skeleton_auth`)에서 실행한다 — 권한·역할·사용자 역할을 잇는 SQL 과 만료 조건을 확인한다.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@Import(IntegrationTestConfiguration::class, TestcontainersConfiguration::class)
@ContextConfiguration(initializers = [TestcontainersConfiguration.Initializer::class])
@Transactional(transactionManager = "authTransactionManager")
class PermissionJdbcRepositoryIntegrationTest(
    private val repository: PermissionJdbcRepository,
    @param:Qualifier("authJdbcTemplate") private val jdbcTemplate: JdbcTemplate,
) : BehaviorSpec({
    val suffix = UUID.randomUUID().toString().take(8)

    fun lastId(): Long = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java) ?: error("LAST_INSERT_ID 없음")

    fun insertRole(code: String): Long {
        jdbcTemplate.update("INSERT INTO roles (code, name) VALUES (?, ?)", "$code-$suffix", code)
        return lastId()
    }

    fun insertPermission(code: String): Long {
        jdbcTemplate.update("INSERT INTO permissions (code, name) VALUES (?, ?)", "$code-$suffix", code)
        return lastId()
    }

    fun grant(roleId: Long, permissionId: Long) {
        jdbcTemplate.update("INSERT INTO role_permissions (role_id, permission_id) VALUES (?, ?)", roleId, permissionId)
    }

    fun assign(userId: Long, roleId: Long, expiresAt: String?) {
        jdbcTemplate.update("INSERT INTO user_roles (user_id, role_id, expires_at) VALUES (?, ?, ?)", userId, roleId, expiresAt)
    }

    Given("사용자가 두 그룹(같은 권한 공유)과 만료된 그룹에 속해 있다") {
        val userId = 990_001L
        val editor = insertRole("jdbc-editor")
        val reviewer = insertRole("jdbc-reviewer")
        val expired = insertRole("jdbc-expired")
        val read = insertPermission("jdbc:read")
        val write = insertPermission("jdbc:write")
        val admin = insertPermission("jdbc:admin")
        grant(editor, read)
        grant(editor, write)
        grant(reviewer, read)
        grant(expired, admin)
        assign(userId, editor, null)
        assign(userId, reviewer, "2999-01-01 00:00:00")
        assign(userId, expired, "2000-01-01 00:00:00")

        When("findAllByUserId 로 조회하면") {
            val ids = repository.findAllByUserId(userId).map { it.id }

            Then("유효한 그룹의 권한만 한 번씩 돌려준다 — 공유 권한은 중복 없이, 만료된 그룹의 권한은 빠진다") {
                ids shouldContainExactlyInAnyOrder listOf(read, write)
            }
        }
    }

    Given("설명·자원·동작·시스템 여부를 채운 권한") {
        val userId = 990_003L
        val role = insertRole("jdbc-mapping")
        jdbcTemplate.update(
            "INSERT INTO permissions (code, name, description, resource_type, action, is_system) VALUES (?, ?, ?, ?, ?, 1)",
            "jdbc:mapped-$suffix",
            "매핑 확인",
            "모든 컬럼을 채운 권한",
            "report",
            "export",
        )
        val permissionId = lastId()
        grant(role, permissionId)
        assign(userId, role, null)

        When("findAllByUserId 로 조회하면") {
            val permission = repository.findAllByUserId(userId).single()

            Then("각 컬럼이 같은 이름의 DTO 필드로 온다") {
                permission.id shouldBe permissionId
                permission.code shouldBe "jdbc:mapped-$suffix"
                permission.name shouldBe "매핑 확인"
                permission.description shouldBe "모든 컬럼을 채운 권한"
                permission.resourceType shouldBe "report"
                permission.action shouldBe "export"
                permission.isSystem shouldBe true
            }
        }
    }

    Given("그룹이 없는 사용자") {
        When("findAllByUserId 로 조회하면") {
            Then("빈 목록이다") {
                repository.findAllByUserId(990_002L).shouldBeEmpty()
            }
        }
    }
})