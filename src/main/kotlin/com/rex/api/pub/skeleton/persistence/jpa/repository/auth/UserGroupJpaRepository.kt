package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.UserGroupJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface UserGroupJpaRepository : JpaRepository<UserGroupJpaEntity, Long> {
    fun findByUserIdAndGroupId(
        userId: Long,
        groupId: Long,
    ): Optional<UserGroupJpaEntity>

    fun findAllByUserId(userId: Long): List<UserGroupJpaEntity>

    fun findAllByGroupId(groupId: Long): List<UserGroupJpaEntity>

    fun deleteByUserIdAndGroupId(
        userId: Long,
        groupId: Long,
    )

    fun existsByUserIdAndGroupId(
        userId: Long,
        groupId: Long,
    ): Boolean

    @Query(
        """
        SELECT ug FROM UserGroupJpaEntity ug
        WHERE ug.userId = :userId
        AND (ug.expiresAt IS NULL OR ug.expiresAt > CURRENT_TIMESTAMP)
    """,
    )
    fun findAllActiveByUserId(
        @Param("userId") userId: Long,
    ): List<UserGroupJpaEntity>
}