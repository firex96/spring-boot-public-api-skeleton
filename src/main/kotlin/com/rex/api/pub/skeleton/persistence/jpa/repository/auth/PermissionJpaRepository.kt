package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.PermissionJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface PermissionJpaRepository : JpaRepository<PermissionJpaEntity, Long> {
    fun findByCode(code: String): Optional<PermissionJpaEntity>

    fun findAllByResourceType(resourceType: String): List<PermissionJpaEntity>

    fun existsByCode(code: String): Boolean

    @Query(
        """
        SELECT DISTINCT p FROM PermissionJpaEntity p
        INNER JOIN GroupPermissionJpaEntity gp ON p.id = gp.permissionId
        INNER JOIN UserGroupJpaEntity ug ON gp.groupId = ug.groupId
        WHERE ug.userId = :userId
        AND (ug.expiresAt IS NULL OR ug.expiresAt > CURRENT_TIMESTAMP)
    """,
    )
    fun findAllByUserId(
        @Param("userId") userId: Long,
    ): List<PermissionJpaEntity>
}