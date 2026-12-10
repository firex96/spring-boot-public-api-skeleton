package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.UserSessionJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.Optional

@Repository
interface UserSessionJpaRepository : JpaRepository<UserSessionJpaEntity, Long> {
    fun findBySessionId(sessionId: String): Optional<UserSessionJpaEntity>

    fun findBySessionIdAndIsRevokedFalse(sessionId: String): Optional<UserSessionJpaEntity>

    fun findAllByUserIdAndIsRevokedFalse(userId: Long): List<UserSessionJpaEntity>

    fun findAllByUserIdAndIsRevokedFalseOrderByLastActivityAtDesc(userId: Long): List<UserSessionJpaEntity>

    fun findAllByUserId(userId: Long): List<UserSessionJpaEntity>

    @Modifying
    @Query("UPDATE UserSessionJpaEntity s SET s.isRevoked = true, s.revokedAt = :revokedAt, s.revokedReason = :reason WHERE s.sessionId = :sessionId")
    fun revokeSession(
        @Param("sessionId") sessionId: String,
        @Param("revokedAt") revokedAt: LocalDateTime,
        @Param("reason") reason: String,
    ): Int

    @Modifying
    @Query("UPDATE UserSessionJpaEntity s SET s.isRevoked = true, s.revokedAt = :revokedAt, s.revokedReason = :reason WHERE s.sessionId IN :sessionIds AND s.isRevoked = false")
    fun revokeSessions(
        @Param("sessionIds") sessionIds: Collection<String>,
        @Param("revokedAt") revokedAt: LocalDateTime,
        @Param("reason") reason: String,
    ): Int

    @Modifying
    @Query("UPDATE UserSessionJpaEntity s SET s.lastActivityAt = :lastActivityAt WHERE s.sessionId = :sessionId")
    fun updateLastActivity(
        @Param("sessionId") sessionId: String,
        @Param("lastActivityAt") lastActivityAt: LocalDateTime,
    ): Int

    fun countByUserIdAndIsRevokedFalse(userId: Long): Long
}