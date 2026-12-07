package com.moongchijang.domain.organizer.domain.entity

import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.global.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(name = "organizer_agreements")
class OrganizerAgreements(
    @Id
    @Column(name = "user_id")
    var userId: Long,

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    var user: User? = null,

    @Column(name = "personal_use_agreed_at")
    var personalUseAgreedAt: LocalDateTime? = null,

    @Column(name = "no_additional_fee_agreed_at")
    var noAdditionalFeeAgreedAt: LocalDateTime? = null,

    @Column(name = "settlement_account_disclosure_agreed_at")
    var settlementAccountDisclosureAgreedAt: LocalDateTime? = null,
) : BaseEntity() {
    fun isCompleted(): Boolean =
        personalUseAgreedAt != null &&
            noAdditionalFeeAgreedAt != null &&
            settlementAccountDisclosureAgreedAt != null
}
