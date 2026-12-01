package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationDecisionRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipantRole
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationStatus
import com.moongchijang.domain.groupbuy.application.dto.toTogetherBuyConfirmationStatus
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationHistoryStatus
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationStatus
import com.moongchijang.domain.participation.domain.entity.confirm
import com.moongchijang.domain.participation.domain.entity.decline
import com.moongchijang.domain.participation.domain.repository.ParticipationConfirmationRepository
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Service
@Transactional
class TogetherBuyConfirmationDecisionCommandService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val participationConfirmationRepository: ParticipationConfirmationRepository,
    private val clock: Clock,
) {
    fun decide(
        groupBuyId: Long,
        userId: Long,
        request: TogetherBuyConfirmationDecisionRequest,
    ): TogetherBuyParticipationResponse {
        val groupBuy = groupBuyRepository.findWithLockById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        val now = clock.kstNow()
        validateConfirmationWindow(groupBuy, now)
        val participation = participationRepository.findByUserIdAndGroupBuyId(userId, groupBuyId)
            ?: throw CustomException(ErrorCode.PARTICIPATION_NOT_FOUND)
        val confirmation = participationConfirmationRepository
            .findFirstByParticipationIdAndStatusOrderByIdDesc(
                participation.id,
                ParticipationConfirmationHistoryStatus.REQUESTED,
            ) ?: throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_RESPONSE_NOT_AVAILABLE)

        if (participation.confirmationStatus != ParticipationConfirmationStatus.REQUESTED) {
            throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_RESPONSE_NOT_AVAILABLE)
        }

        if (request.confirmed) {
            participation.confirmConfirmation(now)
            confirmation.confirm(now)
        } else {
            participation.declineConfirmation(now)
            confirmation.decline(now)
            groupBuy.adjustCurrentQuantityBy(-participation.quantity)
        }

        return participation.toResponse(groupBuy)
    }

    private fun validateConfirmationWindow(groupBuy: GroupBuy, now: LocalDateTime) {
        val deadline = groupBuy.confirmationDeadline
            ?: throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_RESPONSE_NOT_AVAILABLE)
        if (!deadline.isAfter(now)) {
            throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_EXPIRED)
        }
    }

    private fun Participation.toResponse(groupBuy: GroupBuy) = TogetherBuyParticipationResponse(
        participationId = id,
        userId = requireNotNull(user.id),
        nickname = user.nickname,
        role = if (groupBuy.organizer?.id == user.id) {
            TogetherBuyParticipantRole.ORGANIZER
        } else {
            TogetherBuyParticipantRole.PARTICIPANT
        },
        status = if (status == com.moongchijang.domain.participation.domain.entity.ParticipationStatus.CANCELLED) {
            TogetherBuyParticipationStatus.CANCELLED
        } else {
            TogetherBuyParticipationStatus.JOINED
        },
        quantity = quantity,
        productAmount = productAmount,
        confirmationStatus = confirmationStatus.toTogetherBuyConfirmationStatus(),
        quantityAdjusted = false,
        minimumQuantityMet = groupBuy.currentQuantity >= (groupBuy.minQuantity ?: groupBuy.targetQuantity),
    )
}
