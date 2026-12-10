package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.OAuth2ClientJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface OAuth2ClientJpaRepository : JpaRepository<OAuth2ClientJpaEntity, Long> {
    fun findByClientId(clientId: String): Optional<OAuth2ClientJpaEntity>

    fun findByClientIdAndIsActiveTrue(clientId: String): Optional<OAuth2ClientJpaEntity>

    fun existsByClientId(clientId: String): Boolean

    fun findAllByIsActiveTrue(): List<OAuth2ClientJpaEntity>

    fun findAllByIsFirstPartyTrue(): List<OAuth2ClientJpaEntity>
}