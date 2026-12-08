package com.moongchijang.domain.groupbuy.domain.repository

import com.moongchijang.domain.groupbuy.domain.entity.RoomTransitionAuditLog
import org.springframework.data.jpa.repository.JpaRepository

interface RoomTransitionAuditLogRepository : JpaRepository<RoomTransitionAuditLog, Long>
