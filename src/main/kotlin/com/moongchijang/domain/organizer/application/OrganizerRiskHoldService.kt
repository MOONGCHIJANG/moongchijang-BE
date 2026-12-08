package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.domain.repository.OrganizerSettlementAccountRepository
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionReason
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionType
import com.moongchijang.domain.user.domain.repository.UserTransactionRestrictionRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class OrganizerRiskHoldService(
    private val organizerSettlementAccountRepository: OrganizerSettlementAccountRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val userTransactionRestrictionRepository: UserTransactionRestrictionRepository,
    private val organizerPolicyProperties: OrganizerPolicyProperties,
) {
    @Transactional
    fun validateRoomOpening(organizer: User, now: LocalDateTime) {
        val organizerId = requireNotNull(organizer.id)
        if (userTransactionRestrictionRepository.existsByUser_IdAndRestrictionTypeAndStatus(
                organizerId,
                UserTransactionRestrictionType.ROOM_OPENING,
            )
        ) throw CustomException(ErrorCode.GROUPBUY_ROOM_OPENING_RESTRICTED)

        val riskReason = duplicateAccountReason(organizerId) ?: rapidCreationReason(organizerId, now)
        if (riskReason == null) return

        userTransactionRestrictionRepository.save(
            UserTransactionRestriction(
                user = organizer,
                restrictionType = UserTransactionRestrictionType.ROOM_OPENING,
                reason = riskReason,
                triggeredAt = now,
            ),
        )
        throw CustomException(ErrorCode.GROUPBUY_ROOM_OPENING_RESTRICTED)
    }

    private fun duplicateAccountReason(organizerId: Long): UserTransactionRestrictionReason? {
        val account = organizerSettlementAccountRepository.findById(organizerId).orElse(null) ?: return null
        val accountHash = account.accountNumberHash ?: return null
        return UserTransactionRestrictionReason.DUPLICATE_SETTLEMENT_ACCOUNT.takeIf {
            organizerSettlementAccountRepository.existsByBankCodeAndAccountNumberHashAndUserIdNot(
                account.bankCode,
                accountHash,
                organizerId,
            )
        }
    }

    private fun rapidCreationReason(organizerId: Long, now: LocalDateTime): UserTransactionRestrictionReason? =
        UserTransactionRestrictionReason.RAPID_ROOM_CREATION.takeIf {
            groupBuyRepository.countByOrganizer_IdAndCreatedAtGreaterThanEqual(
                organizerId,
                now.minusHours(organizerPolicyProperties.rapidRoomCreationWindowHours),
            ) >= organizerPolicyProperties.rapidRoomCreationLimit
        }
}
