package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.PasswordResetTokenJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.Optional

@Repository
interface PasswordResetTokenJpaRepository : JpaRepository<PasswordResetTokenJpaEntity, Long> {

    fun findByTokenHashAndIsUsedFalse(tokenHash: String): Optional<PasswordResetTokenJpaEntity>

    fun findAllByUserIdAndIsUsedFalseOrderByCreatedAtDesc(userId: Long): List<PasswordResetTokenJpaEntity>

    @Modifying
    @Query("UPDATE PasswordResetTokenJpaEntity t SET t.isUsed = true WHERE t.userId = :userId AND t.isUsed = false")
    fun invalidateAllByUserId(@Param("userId") userId: Long): Int

    @Modifying
    @Query("DELETE FROM PasswordResetTokenJpaEntity t WHERE t.expiresAt < :now")
    fun deleteExpiredTokens(@Param("now") now: LocalDateTime): Int
}