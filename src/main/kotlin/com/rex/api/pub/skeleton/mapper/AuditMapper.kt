package com.rex.api.pub.skeleton.mapper

import com.rex.api.pub.skeleton.config.MapstructConfiguration
import com.rex.api.pub.skeleton.dto.audit.AuditLogDto
import com.rex.api.pub.skeleton.model.audit.AuditLogModel
import com.rex.api.pub.skeleton.persistence.jpa.entity.auth.audit.AuditLogJpaEntity
import org.mapstruct.Mapper

@Mapper(config = MapstructConfiguration::class)
interface AuditMapper {
    // ===== Entity ↔ DTO (EntityService에서 사용) =====

    fun toDto(entity: AuditLogJpaEntity): AuditLogDto

    fun toDtoList(entities: List<AuditLogJpaEntity>): List<AuditLogDto>

    fun toEntity(dto: AuditLogDto): AuditLogJpaEntity

    // ===== DTO ↔ Model (MappingService에서 사용) =====

    fun toModel(dto: AuditLogDto): AuditLogModel

    fun toModelList(dtoList: List<AuditLogDto>): List<AuditLogModel>
}