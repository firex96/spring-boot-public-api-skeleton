package com.rex.api.pub.skeleton.persistence.jpa.service.auth.audit

import com.rex.api.pub.skeleton.dto.audit.AuditLogDto
import com.rex.api.pub.skeleton.enums.auth.AuditEventType
import com.rex.api.pub.skeleton.enums.auth.AuditResult
import com.rex.api.pub.skeleton.mapper.AuditMapper
import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.audit.AuditLogJpaEntity
import com.rex.api.pub.skeleton.persistence.jpa.repository.auth.audit.AuditLogJpaRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 감사 로그 엔티티 서비스
 * Entity ↔ DTO 변환 및 Repository 호출 담당
 */
@Service
@Transactional(readOnly = true, transactionManager = "authTransactionManager")
class AuditLogJpaEntityService(
    private val auditLogRepository: AuditLogJpaRepository,
    private val mapper: AuditMapper,
) {
    /**
     * 감사 로그 저장 — 호출자의 auth 트랜잭션에 **참여**한다(`REQUIRED`).
     *
     * 실패 경로 감사(로그인 실패·잠금·차단·소셜 실패)는 호출자가 `noRollbackFor` 로 커밋을 보장한다
     * (`AuthBizService.login`·`SocialAuthBizService.socialLogin`). 감사 기록은 전부 동기로 여기까지 온다 — `AuditBizService.log`·`logSafely` 는
     * 비동기가 아니다(`@Async` 자기 호출 제거, 감사는 「동기·호출자 트랜잭션 참여」 하나의 계약).
     * `REQUIRES_NEW` 는 같은 auth 풀에서 커넥션이 하나 더 필요해(local·통합 풀 1 → 타임아웃) 쓰지 않는다.
     */
    @Transactional(transactionManager = "authTransactionManager")
    fun create(dto: AuditLogDto): AuditLogDto =
        auditLogRepository.save(mapper.toEntity(dto.fitToColumns())).let { mapper.toDto(it) }

    /**
     * 길이 제한 문자열을 컬럼 길이로 자른다 — 감사는 공격 시도의 기록이라, 긴 입력(로그인 ID 등)이 저장을 실패시켜
     * 실패 감사를 지우고 응답을 500 으로 바꾸면 안 된다. 길이의 출처는 [AuditLogJpaEntity] 의 상수다.
     */
    private fun AuditLogDto.fitToColumns(): AuditLogDto =
        copy(
            eventCategory = eventCategory.fit(AuditLogJpaEntity.EVENT_CATEGORY_LENGTH),
            username = username?.fit(AuditLogJpaEntity.USERNAME_LENGTH),
            ipAddress = ipAddress?.fit(AuditLogJpaEntity.IP_ADDRESS_LENGTH),
            userAgent = userAgent?.fit(AuditLogJpaEntity.USER_AGENT_LENGTH),
            resourceType = resourceType?.fit(AuditLogJpaEntity.RESOURCE_TYPE_LENGTH),
            resourceId = resourceId?.fit(AuditLogJpaEntity.RESOURCE_ID_LENGTH),
            action = action?.fit(AuditLogJpaEntity.ACTION_LENGTH),
            description = description?.fit(AuditLogJpaEntity.DESCRIPTION_LENGTH),
            failureReason = failureReason?.fit(AuditLogJpaEntity.FAILURE_REASON_LENGTH),
            sessionId = sessionId?.fit(AuditLogJpaEntity.SESSION_ID_LENGTH),
            clientId = clientId?.fit(AuditLogJpaEntity.CLIENT_ID_LENGTH),
        )

    /** 앞 [length] 코드 유닛만 남긴다 — 끝이 서로게이트 쌍의 앞쪽 반이면 그 글자를 버려 깨진 문자가 저장되지 않게 한다. */
    private fun String.fit(length: Int): String =
        if (this.length > length && this[length - 1].isHighSurrogate()) substring(0, length - 1) else take(length)

    /**
     * 전체 감사 로그 페이징 조회
     */
    fun getAll(pageable: Pageable): Page<AuditLogDto> =
        auditLogRepository.findAll(pageable).map { mapper.toDto(it) }

    /**
     * 사용자별 감사 로그 조회
     */
    fun getAllByUserId(userId: Long, pageable: Pageable): Page<AuditLogDto> =
        auditLogRepository.findAllByUserId(userId, pageable).map { mapper.toDto(it) }

    /**
     * 이벤트 타입별 감사 로그 조회
     */
    fun getAllByEventType(eventType: AuditEventType, pageable: Pageable): Page<AuditLogDto> =
        auditLogRepository.findAllByEventType(eventType, pageable).map { mapper.toDto(it) }

    /**
     * 감사 로그 검색
     */
    fun getAllByCondition(
        userId: Long?,
        eventType: AuditEventType?,
        eventCategory: String?,
        result: AuditResult?,
        startDate: LocalDateTime?,
        endDate: LocalDateTime?,
        pageable: Pageable,
    ): Page<AuditLogDto> = auditLogRepository.findAllByCondition(
        userId,
        eventType,
        eventCategory,
        result,
        startDate,
        endDate,
        pageable,
    ).map { mapper.toDto(it) }

    /**
     * IP별 로그인 실패 횟수 조회
     */
    fun countLoginFailuresByIp(ipAddress: String, since: LocalDateTime): Long =
        auditLogRepository.countLoginFailuresByIpSince(ipAddress, since)

    /**
     * 사용자명별 로그인 실패 횟수 조회
     */
    fun countLoginFailuresByUsername(username: String, since: LocalDateTime): Long =
        auditLogRepository.countLoginFailuresByUsernameSince(username, since)
}