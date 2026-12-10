package com.rex.api.pub.skeleton.persistence.jdbc.repository.main

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations
import org.springframework.stereotype.Repository

/**
 * 상품 JDBC 리포지토리 — `NamedParameterJdbcOperations` 로 SQL 을 실행하는 클래스 형태(`.claude/rules/conventions.md` 「데이터베이스」 4).
 * 데이터소스는 한정자로 고른다(`skeleton_main` — primary 도 적는다).
 */
@Repository
class ProductJdbcRepository(
    @param:Qualifier("mainNamedParameterJdbcOperations")
    private val namedParameterJdbcOperations: NamedParameterJdbcOperations,
) {
    /** 카테고리의 판매 중 상품 ID 목록. */
    fun findAllProductIdByCategoryId(categoryId: Long): List<Long> =
        namedParameterJdbcOperations.queryForList(
            """
SELECT  prd.product_id
FROM    product AS prd
WHERE   prd.category_id = :CATEGORY_ID
AND     prd.status = 'OnSale'
;
            """.trimIndent(),
            MapSqlParameterSource("CATEGORY_ID", categoryId),
            Long::class.javaObjectType,
        ).filterNotNull()
}