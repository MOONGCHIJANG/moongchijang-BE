package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationHistoryStatus
import com.moongchijang.domain.participation.domain.entity.autoExclude
import com.moongchijang.domain.participation.domain.repository.ParticipationConfirmationRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Service
@Transactional
class TogetherBuyConfirmationExpirationService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationConfirmationRepository: ParticipationConfirmationRepository,
    private val clock: Clock,
) {
    fun expirePendingConfirmations() {
        expirePendingConfirmationsAt(clock.kstNow())
    }

    fun expirePendingConfirmationsAt(now: LocalDateTime) {
        participationConfirmationRepository
            .findDistinctExpiredGroupBuyIds(ParticipationConfirmationHistoryStatus.REQUESTED, now)
            .forEach { expireGroup(it, now) }
    }

    fun expireGroup(groupBuyId: Long, now: LocalDateTime) {
        val groupBuy = groupBuyRepository.findWithLockById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        val expiredConfirmations = participationConfirmationRepository.findAllExpiredByGroupBuyIdAndStatus(
            groupBuyId,
            ParticipationConfirmationHistoryStatus.REQUESTED,
            now,
        )
        expiredConfirmations.forEach { confirmation ->
            val participation = confirmation.participation
            participation.excludeUnconfirmed(now)
            confirmation.autoExclude(now)
            groupBuy.adjustCurrentQuantityBy(-participation.quantity)
        }
    }
}
