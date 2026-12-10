package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.enums.auth.UserStatus
import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.UserJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface UserJpaRepository : JpaRepository<UserJpaEntity, Long> {
    fun findByLoginId(loginId: String): Optional<UserJpaEntity>

    fun findByEmail(email: String): Optional<UserJpaEntity>

    fun existsByLoginId(loginId: String): Boolean

    fun existsByEmail(email: String): Boolean

    fun findByLoginIdAndStatus(
        loginId: String,
        status: UserStatus,
    ): Optional<UserJpaEntity>
}