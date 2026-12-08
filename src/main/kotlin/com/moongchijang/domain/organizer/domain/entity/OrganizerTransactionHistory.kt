package com.moongchijang.domain.organizer.domain.entity

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.global.entity.BaseEntity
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
    name = "organizer_transaction_histories",
    uniqueConstraints = [UniqueConstraint(name = "uk_organizer_transaction_histories_group_buy", columnNames = ["group_buy_id"])],
    indexes = [Index(name = "idx_organizer_transaction_histories_organizer_occurred", columnList = "organizer_user_id,occurred_at")],
)
class OrganizerTransactionHistory(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organizer_user_id", nullable = false)
    var organizer: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_buy_id", nullable = false)
    var groupBuy: GroupBuy,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    var outcome: OrganizerTransactionOutcome,

    @Column(name = "occurred_at", nullable = false)
    var occurredAt: LocalDateTime,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0L,
) : BaseEntity()
