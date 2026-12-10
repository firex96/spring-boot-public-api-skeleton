package com.rex.api.pub.skeleton.persistence.jpa.repository.auth

import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.GroupPermissionJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface GroupPermissionJpaRepository : JpaRepository<GroupPermissionJpaEntity, Long> {
    fun findAllByGroupId(groupId: Long): List<GroupPermissionJpaEntity>

    fun findAllByPermissionId(permissionId: Long): List<GroupPermissionJpaEntity>

    fun deleteByGroupIdAndPermissionId(
        groupId: Long,
        permissionId: Long,
    )

    fun deleteByGroupId(groupId: Long)

    fun existsByGroupIdAndPermissionId(
        groupId: Long,
        permissionId: Long,
    ): Boolean
}