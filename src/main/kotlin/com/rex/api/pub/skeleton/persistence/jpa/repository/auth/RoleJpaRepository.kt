package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.RoleJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface RoleJpaRepository : JpaRepository<RoleJpaEntity, Long> {
    fun findByCode(code: String): Optional<RoleJpaEntity>

    fun findByIsDefaultTrue(): Optional<RoleJpaEntity>

    fun findAllByIsSystemTrue(): List<RoleJpaEntity>

    fun existsByCode(code: String): Boolean
}