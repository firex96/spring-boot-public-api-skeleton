package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.OAuth2RefreshTokenJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.Optional

@Repository
interface OAuth2RefreshTokenJpaRepository : JpaRepository<OAuth2RefreshTokenJpaEntity, Long> {
    fun findByTokenId(tokenId: String): Optional<OAuth2RefreshTokenJpaEntity>

    fun findByTokenIdAndIsRevokedFalse(tokenId: String): Optional<OAuth2RefreshTokenJpaEntity>

    fun findAllByClientIdAndIsRevokedFalse(clientId: String): List<OAuth2RefreshTokenJpaEntity>

    fun findAllByUserIdAndIsRevokedFalse(userId: Long): List<OAuth2RefreshTokenJpaEntity>

    @Modifying
    @Query(
        "UPDATE OAuth2RefreshTokenJpaEntity t SET t.isRevoked = true, t.revokedAt = :revokedAt WHERE t.tokenId = :tokenId",
    )
    fun revokeByTokenId(
        @Param("tokenId") tokenId: String,
        @Param("revokedAt") revokedAt: LocalDateTime,
    ): Int

    @Modifying
    @Query(
        "UPDATE OAuth2RefreshTokenJpaEntity t SET t.isRevoked = true, t.revokedAt = :revokedAt WHERE t.clientId = :clientId AND t.isRevoked = false",
    )
    fun revokeByClientId(
        @Param("clientId") clientId: String,
        @Param("revokedAt") revokedAt: LocalDateTime,
    ): Int

    @Modifying
    @Query(
        "UPDATE OAuth2RefreshTokenJpaEntity t SET t.isRevoked = true, t.revokedAt = :revokedAt WHERE t.userId = :userId AND t.isRevoked = false",
    )
    fun revokeByUserId(
        @Param("userId") userId: Long,
        @Param("revokedAt") revokedAt: LocalDateTime,
    ): Int

    @Modifying
    @Query("DELETE FROM OAuth2RefreshTokenJpaEntity t WHERE t.expiresAt < :now AND t.isRevoked = true")
    fun deleteExpiredAndRevoked(@Param("now") now: LocalDateTime): Int
}