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
@Table(name = "organizer_settlement_accounts")
class OrganizerSettlementAccount(
    @Id
    @Column(name = "user_id")
    var userId: Long,

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    var user: User? = null,

    @Column(name = "bank_code", nullable = false, length = 20)
    var bankCode: String,

    @Column(name = "account_number_encrypted", nullable = false, length = 512)
    var accountNumberEncrypted: String,

    @Column(name = "account_number_hash", length = 64)
    var accountNumberHash: String? = null,

    @Column(name = "account_holder_name_encrypted", nullable = false, length = 512)
    var accountHolderNameEncrypted: String,

    @Column(nullable = false, length = 30)
    var provider: String,

    @Column(name = "provider_verification_id", nullable = false, length = 100)
    var providerVerificationId: String,

    @Column(name = "verified_at", nullable = false)
    var verifiedAt: LocalDateTime,
) : BaseEntity()
