package com.moongchijang.domain.user.application

import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionStatus
import com.moongchijang.domain.user.domain.repository.UserTransactionRestrictionRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

data class TransactionRestrictionResponse(
    val id: Long,
    val userId: Long,
    val nickname: String?,
    val restrictionType: String,
    val reason: String,
    val status: String,
    val triggeredAt: LocalDateTime,
    val releasedAt: LocalDateTime?,
    val releaseReason: String?,
) {
    companion object {
        fun from(restriction: UserTransactionRestriction) = TransactionRestrictionResponse(
            id = restriction.id,
            userId = requireNotNull(restriction.user.id),
            nickname = restriction.user.nickname,
            restrictionType = restriction.restrictionType.name,
            reason = restriction.reason.name,
            status = restriction.status.name,
            triggeredAt = restriction.triggeredAt,
            releasedAt = restriction.releasedAt,
            releaseReason = restriction.releaseReason,
        )
    }
}

data class TransactionRestrictionPageResponse(
    val content: List<TransactionRestrictionResponse>,
    val totalElements: Long,
    val totalPages: Int,
    val number: Int,
    val size: Int,
) {
    companion object {
        fun from(page: Page<UserTransactionRestriction>) = TransactionRestrictionPageResponse(
            content = page.content.map(TransactionRestrictionResponse::from),
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            number = page.number,
            size = page.size,
        )
    }
}

@Service
class TransactionRestrictionQueryService(
    private val userTransactionRestrictionRepository: UserTransactionRestrictionRepository,
) {
    @Transactional(readOnly = true)
    fun getMyRestrictions(userId: Long, pageable: Pageable): TransactionRestrictionPageResponse =
        TransactionRestrictionPageResponse.from(userTransactionRestrictionRepository.findByUser_IdOrderByTriggeredAtDesc(userId, pageable))

    @Transactional(readOnly = true)
    fun getAdminRestrictions(status: UserTransactionRestrictionStatus, pageable: Pageable): TransactionRestrictionPageResponse =
        TransactionRestrictionPageResponse.from(userTransactionRestrictionRepository.findByStatusOrderByTriggeredAtDesc(status, pageable))
}
