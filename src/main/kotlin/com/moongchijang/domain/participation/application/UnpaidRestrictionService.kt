package com.moongchijang.domain.participation.application

import com.moongchijang.domain.groupbuy.domain.repository.SettlementTransferRepository
import com.moongchijang.domain.groupbuy.domain.entity.SettlementTransferStatus
import com.moongchijang.domain.participation.domain.entity.UnpaidHistory
import com.moongchijang.domain.participation.domain.repository.UnpaidHistoryRepository
import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionReason
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionStatus
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionType
import com.moongchijang.domain.user.domain.repository.UserRepository
import com.moongchijang.domain.user.domain.repository.UserTransactionRestrictionRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class UnpaidRestrictionService(
    private val settlementTransferRepository: SettlementTransferRepository,
    private val unpaidHistoryRepository: UnpaidHistoryRepository,
    private val userTransactionRestrictionRepository: UserTransactionRestrictionRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun recordUnpaid(settlementTransferId: Long, occurredAt: LocalDateTime) {
        val transfer = settlementTransferRepository.findByIdForUpdate(settlementTransferId)
            ?: throw CustomException(ErrorCode.SETTLEMENT_TRANSFER_NOT_FOUND)
        val userId = transfer.participation.user.id ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
        val user = userRepository.findWithLockByIdAndDeletedAtIsNull(userId)
            ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
        if (unpaidHistoryRepository.existsBySettlementTransfer_Id(settlementTransferId)) return
        if (transfer.status !in setOf(SettlementTransferStatus.PENDING, SettlementTransferStatus.SUBMITTED)) {
            throw CustomException(ErrorCode.SETTLEMENT_TRANSFER_UNPAID_NOT_ALLOWED)
        }

        transfer.markUnpaid(occurredAt)
        unpaidHistoryRepository.save(
            UnpaidHistory(
                user = user,
                groupBuy = transfer.roomSettlement.groupBuy,
                settlementTransfer = transfer,
                occurredAt = occurredAt,
            ),
        )
        if (unpaidHistoryRepository.countByUser_Id(userId) < UNPAID_RESTRICTION_THRESHOLD) {
            return
        }
        if (userTransactionRestrictionRepository.existsByUser_IdAndRestrictionTypeAndStatus(
                userId = userId,
                restrictionType = UserTransactionRestrictionType.PARTICIPATION,
            )
        ) return

        userTransactionRestrictionRepository.save(
            UserTransactionRestriction(
                user = user,
                restrictionType = UserTransactionRestrictionType.PARTICIPATION,
                reason = UserTransactionRestrictionReason.UNPAID_THRESHOLD,
                triggeredAt = occurredAt,
            ),
        )
    }

    @Transactional(readOnly = true)
    fun validateParticipationAllowed(userId: Long) {
        if (isParticipationRestricted(userId)) {
            throw CustomException(ErrorCode.GROUPBUY_PARTICIPATION_RESTRICTED)
        }
    }

    @Transactional(readOnly = true)
    fun isParticipationRestricted(userId: Long): Boolean =
        userTransactionRestrictionRepository.existsByUser_IdAndRestrictionTypeAndStatus(
            userId = userId,
            restrictionType = UserTransactionRestrictionType.PARTICIPATION,
        )

    @Transactional
    fun releaseTransactionRestriction(
        restrictionId: Long,
        adminUserId: Long,
        reason: String,
        releasedAt: LocalDateTime,
    ) {
        val restriction = userTransactionRestrictionRepository.findByIdForUpdate(restrictionId)
            ?: throw CustomException(ErrorCode.USER_TRANSACTION_RESTRICTION_NOT_FOUND)
        if (restriction.status != UserTransactionRestrictionStatus.ACTIVE) {
            throw CustomException(ErrorCode.USER_TRANSACTION_RESTRICTION_NOT_ACTIVE)
        }
        val admin = userRepository.findByIdAndDeletedAtIsNull(adminUserId)
            ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
        restriction.release(admin, reason, releasedAt)
    }

    companion object {
        const val UNPAID_RESTRICTION_THRESHOLD = 2L
    }
}
