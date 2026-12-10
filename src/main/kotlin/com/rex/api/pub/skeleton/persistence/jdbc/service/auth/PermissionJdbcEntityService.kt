package com.rex.api.pub.skeleton.persistence.jdbc.service.auth

import com.rex.api.pub.skeleton.dto.auth.PermissionDto
import com.rex.api.pub.skeleton.persistence.jdbc.repository.auth.PermissionJdbcRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** 권한 JDBC 엔티티 서비스 — 여러 테이블을 잇는 권한 조회. 단일 테이블 조회·변경은 `PermissionJpaEntityService` 다. */
@Service
@Transactional(readOnly = true, transactionManager = "authTransactionManager")
class PermissionJdbcEntityService(
    private val permissionJdbcRepository: PermissionJdbcRepository,
) {
    /** 사용자가 속한(만료되지 않은) 그룹에 부여된 권한 전부. */
    fun getAllByUserId(userId: Long): List<PermissionDto> = permissionJdbcRepository.findAllByUserId(userId)
}