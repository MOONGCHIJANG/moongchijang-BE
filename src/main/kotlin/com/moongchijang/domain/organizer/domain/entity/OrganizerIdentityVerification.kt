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
@Table(name = "organizer_identity_verifications")
class OrganizerIdentityVerification(
    @Id
    @Column(name = "user_id")
    var userId: Long,

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    var user: User? = null,

    @Column(nullable = false, length = 30)
    var provider: String,

    @Column(name = "provider_verification_id", nullable = false, length = 100)
    var providerVerificationId: String,

    @Column(name = "verified_name_encrypted", nullable = false, length = 512)
    var verifiedNameEncrypted: String,

    @Column(name = "ci_hash", length = 64)
    var ciHash: String? = null,

    @Column(name = "verified_at", nullable = false)
    var verifiedAt: LocalDateTime,
) : BaseEntity()
