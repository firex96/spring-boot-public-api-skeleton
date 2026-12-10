package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.PermissionJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface PermissionJpaRepository : JpaRepository<PermissionJpaEntity, Long> {
    fun findByCode(code: String): Optional<PermissionJpaEntity>

    fun findAllByResourceType(resourceType: String): List<PermissionJpaEntity>

    fun existsByCode(code: String): Boolean
}