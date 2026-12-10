package com.rex.api.pub.skeleton.persistence.jpa.entity.auth.audit

import com.rex.api.pub.skeleton.enums.auth.AuditEventType
import com.rex.api.pub.skeleton.enums.auth.AuditResult
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDateTime

/**
 * 감사 로그 엔티티
 * 시스템 내 주요 이벤트 및 행위를 추적합니다.
 */
@Entity
@Table(
    name = "audit_logs",
    indexes = [
        Index(name = "IX_audit_logs_user_id", columnList = "user_id"),
        Index(name = "IX_audit_logs_event_type", columnList = "event_type"),
        Index(name = "IX_audit_logs_created_at", columnList = "created_at"),
        Index(name = "IX_audit_logs_resource_type", columnList = "resource_type"),
    ],
)
class AuditLogJpaEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    var eventType: AuditEventType,

    @Column(name = "event_category", nullable = false, length = EVENT_CATEGORY_LENGTH)
    var eventCategory: String,

    @Column(name = "user_id")
    var userId: Long? = null,

    @Column(name = "username", length = USERNAME_LENGTH)
    var username: String? = null,

    @Column(name = "ip_address", length = IP_ADDRESS_LENGTH)
    var ipAddress: String? = null,

    @Column(name = "user_agent", length = USER_AGENT_LENGTH)
    var userAgent: String? = null,

    @Column(name = "resource_type", length = RESOURCE_TYPE_LENGTH)
    var resourceType: String? = null,

    @Column(name = "resource_id", length = RESOURCE_ID_LENGTH)
    var resourceId: String? = null,

    @Column(name = "action", length = ACTION_LENGTH)
    var action: String? = null,

    @Column(name = "description", length = DESCRIPTION_LENGTH)
    var description: String? = null,

    @Column(name = "old_value", columnDefinition = "NVARCHAR(MAX)")
    var oldValue: String? = null,

    @Column(name = "new_value", columnDefinition = "NVARCHAR(MAX)")
    var newValue: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20)
    var result: AuditResult = AuditResult.SUCCESS,

    @Column(name = "failure_reason", length = FAILURE_REASON_LENGTH)
    var failureReason: String? = null,

    @Column(name = "session_id", length = SESSION_ID_LENGTH)
    var sessionId: String? = null,

    @Column(name = "client_id", length = CLIENT_ID_LENGTH)
    var clientId: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.now(),
) {
    /** 길이 제한 컬럼의 길이 — `@Column(length)` 와 저장 전 자르기(`AuditLogJpaEntityService.create`)가 같은 값을 쓴다. DDL `V1__create_auth_schema.sql` 의 `audit_logs` 와 같다. */
    companion object {
        const val EVENT_CATEGORY_LENGTH = 50
        const val USERNAME_LENGTH = 100
        const val IP_ADDRESS_LENGTH = 45
        const val USER_AGENT_LENGTH = 500
        const val RESOURCE_TYPE_LENGTH = 50
        const val RESOURCE_ID_LENGTH = 100
        const val ACTION_LENGTH = 50
        const val DESCRIPTION_LENGTH = 1000
        const val FAILURE_REASON_LENGTH = 500
        const val SESSION_ID_LENGTH = 64
        const val CLIENT_ID_LENGTH = 64
    }
}