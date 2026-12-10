package com.rex.api.pub.skeleton.persistence.jdbc.main

import com.rex.api.pub.skeleton.config.IntegrationTestConfiguration
import com.rex.api.pub.skeleton.config.TestcontainersConfiguration
import com.rex.api.pub.skeleton.enums.ProductStatus
import com.rex.api.pub.skeleton.persistence.jdbc.repository.main.ProductJdbcRepository
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration
import org.springframework.transaction.annotation.Transactional

/**
 * ProductJdbcRepository 를 실제 MySQL(Testcontainers)에서 실행한다 — SQL·바인드·데이터소스 배선을 함께 확인한다.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@Import(IntegrationTestConfiguration::class, TestcontainersConfiguration::class)
@ContextConfiguration(initializers = [TestcontainersConfiguration.Initializer::class])
@Transactional(transactionManager = "mainTransactionManager")
class ProductJdbcRepositoryIntegrationTest(
    private val repository: ProductJdbcRepository,
    @param:Qualifier("mainJdbcTemplate") private val jdbcTemplate: JdbcTemplate,
) : BehaviorSpec({
    /** 상품 한 행을 넣고 그 ID 를 돌려준다 — 기대값은 넣은 ID 로 정하고 같은 조건의 SQL 로 다시 구하지 않는다. */
    fun insertProduct(categoryId: Long, status: ProductStatus): Long {
        jdbcTemplate.update(
            "INSERT INTO product (status, name, description, price, category_id, created_by, created_at, updated_by, updated_at) " +
                "VALUES (?, ?, NULL, 1000, ?, 0, NOW(6), 0, NOW(6))",
            status.value,
            "jdbc-repository-$categoryId-${status.value}",
            categoryId,
        )
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java) ?: error("LAST_INSERT_ID 없음")
    }

    Given("카테고리에 판매 중·품절 상품과 다른 카테고리 판매 중 상품이 있다") {
        val onSale = listOf(insertProduct(CATEGORY_ID, ProductStatus.ON_SALE), insertProduct(CATEGORY_ID, ProductStatus.ON_SALE))
        insertProduct(CATEGORY_ID, ProductStatus.SOLD_OUT)
        insertProduct(OTHER_CATEGORY_ID, ProductStatus.ON_SALE)

        When("findAllProductIdByCategoryId 로 조회하면") {
            val ids = repository.findAllProductIdByCategoryId(CATEGORY_ID)

            Then("그 카테고리의 판매 중 상품 ID 만 돌려준다") {
                ids shouldContainExactlyInAnyOrder onSale
            }
        }

        When("상품이 없는 카테고리로 조회하면") {
            Then("빈 목록이다") {
                repository.findAllProductIdByCategoryId(EMPTY_CATEGORY_ID).shouldBeEmpty()
            }
        }
    }
}) {
    companion object {
        private const val CATEGORY_ID = 990_001L
        private const val OTHER_CATEGORY_ID = 990_002L
        private const val EMPTY_CATEGORY_ID = 990_003L
    }
}