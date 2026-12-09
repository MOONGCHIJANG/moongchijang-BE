package com.moongchijang.domain.participation.domain.entity

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.SettlementTransfer
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.global.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.LocalDateTime

@Entity
@Table(
    name = "unpaid_histories",
    uniqueConstraints = [UniqueConstraint(name = "uk_unpaid_histories_settlement_transfer", columnNames = ["settlement_transfer_id"])],
    indexes = [Index(name = "idx_unpaid_histories_user_occurred", columnList = "user_id,occurred_at")],
)
class UnpaidHistory(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_buy_id", nullable = false)
    var groupBuy: GroupBuy,

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_transfer_id", nullable = false)
    var settlementTransfer: SettlementTransfer,

    @Column(name = "occurred_at", nullable = false)
    var occurredAt: LocalDateTime,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0L,
) : BaseEntity()
