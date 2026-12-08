package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.RoomAuditActorRole
import com.moongchijang.domain.groupbuy.domain.entity.RoomAuditEventType
import com.moongchijang.domain.groupbuy.domain.entity.RoomAuditSubjectType
import com.moongchijang.domain.groupbuy.domain.entity.RoomTransitionAuditLog
import com.moongchijang.domain.groupbuy.domain.repository.RoomTransitionAuditLogRepository
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.user.domain.entity.User
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class RoomTransitionAuditService(
    private val repository: RoomTransitionAuditLogRepository,
) {
    fun roomCreated(room: GroupBuy, actor: User, requestId: String, now: LocalDateTime) {
        save(
            room = room,
            subjectType = RoomAuditSubjectType.GROUP_BUY,
            subjectId = room.id,
            eventType = RoomAuditEventType.ROOM_CREATED,
            beforeStatus = null,
            afterStatus = room.status.name,
            beforeQuantity = 0,
            afterQuantity = room.currentQuantity,
            beforeAmount = 0,
            afterAmount = room.price * room.currentQuantity,
            actor = actor,
            actorRole = RoomAuditActorRole.ORGANIZER,
            reasonCode = "ROOM_CREATE",
            requestId = requestId,
            now = now,
        )
    }

    fun participationUpserted(
        room: GroupBuy,
        participation: Participation,
        actor: User,
        beforeQuantity: Int?,
        beforeAmount: Int?,
        requestId: String,
        now: LocalDateTime,
    ) {
        if (beforeQuantity == participation.quantity && beforeAmount == participation.productAmount) {
            return
        }
        save(
            room = room,
            subjectType = RoomAuditSubjectType.PARTICIPATION,
            subjectId = participation.id,
            eventType = RoomAuditEventType.PARTICIPATION_UPSERTED,
            beforeStatus = if (beforeQuantity == null) null else participation.status.name,
            afterStatus = participation.status.name,
            beforeQuantity = beforeQuantity,
            afterQuantity = participation.quantity,
            beforeAmount = beforeAmount,
            afterAmount = participation.productAmount,
            actor = actor,
            actorRole = if (room.organizer?.id == actor.id) {
                RoomAuditActorRole.ORGANIZER
            } else {
                RoomAuditActorRole.PARTICIPANT
            },
            reasonCode = if (beforeQuantity == null) {
                "PARTICIPATION_CREATE"
            } else {
                "PARTICIPATION_QUANTITY_CHANGE"
            },
            requestId = requestId,
            now = now,
        )
    }

    fun participationCancelled(room: GroupBuy, participation: Participation, requestId: String, now: LocalDateTime) {
        save(
            room = room,
            subjectType = RoomAuditSubjectType.PARTICIPATION,
            subjectId = participation.id,
            eventType = RoomAuditEventType.PARTICIPATION_CANCELLED,
            beforeStatus = participation.status.name,
            afterStatus = "DELETED",
            beforeQuantity = participation.quantity,
            afterQuantity = 0,
            beforeAmount = participation.productAmount,
            afterAmount = 0,
            actor = participation.user,
            actorRole = RoomAuditActorRole.PARTICIPANT,
            reasonCode = "PARTICIPATION_CANCEL",
            requestId = requestId,
            now = now,
        )
    }

    private fun save(
        room: GroupBuy,
        subjectType: RoomAuditSubjectType,
        subjectId: Long,
        eventType: RoomAuditEventType,
        beforeStatus: String?,
        afterStatus: String?,
        beforeQuantity: Int?,
        afterQuantity: Int?,
        beforeAmount: Int?,
        afterAmount: Int?,
        actor: User,
        actorRole: RoomAuditActorRole,
        reasonCode: String,
        requestId: String,
        now: LocalDateTime,
    ) {
        repository.save(
            RoomTransitionAuditLog(
                groupBuy = room,
                subjectType = subjectType,
                subjectId = subjectId,
                eventType = eventType,
                beforeStatus = beforeStatus,
                afterStatus = afterStatus,
                beforeQuantity = beforeQuantity,
                afterQuantity = afterQuantity,
                beforeAmount = beforeAmount,
                afterAmount = afterAmount,
                actor = actor,
                actorRole = actorRole,
                reasonCode = reasonCode,
                requestId = requestId,
                occurredAt = now,
                createdAt = now,
            ),
        )
    }
}
