package com.moongchijang.domain.user.domain.entity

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
import java.time.LocalDateTime

@Entity
@Table(
    name = "user_transaction_restrictions",
    indexes = [
        Index(name = "idx_user_transaction_restrictions_user_status", columnList = "user_id,status"),
        Index(name = "idx_user_transaction_restrictions_status_type", columnList = "status,restriction_type"),
    ],
)
class UserTransactionRestriction(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,

    @Enumerated(EnumType.STRING)
    @Column(name = "restriction_type", nullable = false, length = 30)
    var restrictionType: UserTransactionRestrictionType,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    var reason: UserTransactionRestrictionReason,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: UserTransactionRestrictionStatus = UserTransactionRestrictionStatus.ACTIVE,

    @Column(name = "triggered_at", nullable = false)
    var triggeredAt: LocalDateTime,

    @Column(name = "released_at")
    var releasedAt: LocalDateTime? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "released_by_user_id")
    var releasedBy: User? = null,

    @Column(name = "release_reason", length = 500)
    var releaseReason: String? = null,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0L,
) : BaseEntity() {
    fun release(releasedBy: User, reason: String, releasedAt: LocalDateTime) {
        check(status == UserTransactionRestrictionStatus.ACTIVE) { "Only active restrictions can be released" }
        status = UserTransactionRestrictionStatus.RELEASED
        this.releasedBy = releasedBy
        releaseReason = reason
        this.releasedAt = releasedAt
    }
}
