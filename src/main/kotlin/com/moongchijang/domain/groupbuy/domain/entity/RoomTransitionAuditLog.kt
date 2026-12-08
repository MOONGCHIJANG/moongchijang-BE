package com.moongchijang.domain.groupbuy.domain.entity

import com.moongchijang.domain.user.domain.entity.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.LocalDateTime

@Entity
@Table(
    name = "room_transition_audit_logs",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_room_transition_audits_event_request",
            columnNames = ["subject_type", "subject_id", "event_type", "request_id"],
        ),
    ],
    indexes = [
        Index(name = "idx_room_transition_audits_room_occurred", columnList = "group_buy_id, occurred_at"),
        Index(name = "idx_room_transition_audits_subject_occurred", columnList = "subject_type, subject_id, occurred_at"),
    ],
)
class RoomTransitionAuditLog(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_buy_id", nullable = false)
    var groupBuy: GroupBuy,

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 40)
    var subjectType: RoomAuditSubjectType,

    @Column(name = "subject_id", nullable = false)
    var subjectId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 60)
    var eventType: RoomAuditEventType,

    @Column(name = "before_status", length = 40)
    var beforeStatus: String? = null,

    @Column(name = "after_status", length = 40)
    var afterStatus: String? = null,

    @Column(name = "before_quantity")
    var beforeQuantity: Int? = null,

    @Column(name = "after_quantity")
    var afterQuantity: Int? = null,

    @Column(name = "before_amount")
    var beforeAmount: Int? = null,

    @Column(name = "after_amount")
    var afterAmount: Int? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    var actor: User? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, length = 30)
    var actorRole: RoomAuditActorRole,

    @Column(name = "reason_code", nullable = false, length = 60)
    var reasonCode: String,

    @Column(name = "request_id", nullable = false, length = 100)
    var requestId: String,

    @Column(name = "occurred_at", nullable = false)
    var occurredAt: LocalDateTime,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0L,
)

enum class RoomAuditSubjectType { GROUP_BUY, PARTICIPATION }

enum class RoomAuditEventType { ROOM_CREATED, PARTICIPATION_UPSERTED, PARTICIPATION_CANCELLED }

enum class RoomAuditActorRole { ORGANIZER, PARTICIPANT }
