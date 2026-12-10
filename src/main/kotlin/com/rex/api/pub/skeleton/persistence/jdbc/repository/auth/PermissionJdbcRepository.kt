package com.rex.api.pub.skeleton.persistence.jdbc.repository.auth

import com.rex.api.pub.skeleton.dto.auth.PermissionDto
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations
import org.springframework.stereotype.Repository

/**
 * 권한 JDBC 리포지토리 — 여러 테이블을 잇는 조회는 JPA Join 대신 여기서 SQL 로 한다(`.claude/rules/conventions.md` 「타입 선언」·「데이터베이스」 4).
 * 데이터소스는 `skeleton_auth` 를 한정자로 고른다.
 */
@Repository
class PermissionJdbcRepository(
    @param:Qualifier("authNamedParameterJdbcOperations")
    private val namedParameterJdbcOperations: NamedParameterJdbcOperations,
) {
    /** 사용자가 속한 만료되지 않은 그룹(역할)에 부여된 권한 — 여러 그룹에 같은 권한이 있어도 한 번. */
    fun findAllByUserId(userId: Long): List<PermissionDto> =
        namedParameterJdbcOperations.query(
            """
SELECT  DISTINCT prm.id,
        prm.code,
        prm.name,
        prm.description,
        prm.resource_type,
        prm.action,
        prm.is_system,
        prm.created_at
FROM    permissions AS prm
        INNER JOIN role_permissions AS rp
            ON rp.permission_id = prm.id
        INNER JOIN user_roles AS ur
            ON ur.role_id = rp.role_id
WHERE   ur.user_id = :USER_ID
AND     (ur.expires_at IS NULL OR ur.expires_at > NOW(6))
;
            """.trimIndent(),
            MapSqlParameterSource("USER_ID", userId),
            PERMISSION_ROW_MAPPER,
        )

    companion object {
        private val PERMISSION_ROW_MAPPER =
            RowMapper { rs, _ ->
                PermissionDto(
                    id = rs.getLong("id"),
                    code = rs.getString("code"),
                    name = rs.getString("name"),
                    description = rs.getString("description"),
                    resourceType = rs.getString("resource_type"),
                    action = rs.getString("action"),
                    isSystem = rs.getBoolean("is_system"),
                    createdAt = rs.getTimestamp("created_at").toLocalDateTime(),
                )
            }
    }
}