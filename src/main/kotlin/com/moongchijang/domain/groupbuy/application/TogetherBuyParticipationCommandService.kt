package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipantRole
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationStatus
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationUpsertRequest
import com.moongchijang.domain.groupbuy.application.dto.toTogetherBuyConfirmationStatus
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.entity.ParticipationStatus
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.domain.payment.domain.entity.PaymentOrderStatus
import com.moongchijang.domain.payment.domain.repository.PaymentOrderRepository
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicyService
import com.moongchijang.domain.participation.application.UnpaidRestrictionService
import com.moongchijang.domain.user.domain.repository.UserRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import org.slf4j.MDC
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

@Service
@Transactional
class TogetherBuyParticipationCommandService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val userRepository: UserRepository,
    private val organizerOpeningPolicyService: OrganizerOpeningPolicyService,
    private val paymentOrderRepository: PaymentOrderRepository,
    private val unpaidRestrictionService: UnpaidRestrictionService,
    private val roomTransitionAuditService: RoomTransitionAuditService,
    private val clock: Clock,
) {
    fun upsert(
        groupBuyId: Long,
        userId: Long,
        request: TogetherBuyParticipationUpsertRequest,
    ): TogetherBuyParticipationResponse {
        val groupBuy = findAvailableRoom(groupBuyId)
        val user = userRepository.findByIdAndDeletedAtIsNull(userId)
            ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
        unpaidRestrictionService.validateParticipationAllowed(userId)
        val existing = participationRepository.findByUserIdAndGroupBuyId(userId, groupBuyId)

        if (groupBuy.isSoloRoom && existing == null) {
            throw CustomException(ErrorCode.GROUPBUY_NOT_RECRUITING)
        }

        val openingPolicy = groupBuy.organizer?.id?.let(organizerOpeningPolicyService::getPolicy)
        validateParticipantLimit(groupBuyId, existing, openingPolicy)

        val existingQuantity = existing?.quantity ?: 0
        val existingAmount = existing?.productAmount
        val availableForUser = groupBuy.maxQuantity - (groupBuy.currentQuantity - existingQuantity)
        if (availableForUser < 1) {
            throw CustomException(ErrorCode.GROUPBUY_SOLD_OUT)
        }

        val quantity = minOf(request.quantity, availableForUser)
        val quantityAdjusted = quantity != request.quantity
        validateNewOrganizerAmountLimit(groupBuy, existingQuantity, quantity, openingPolicy?.maxRoomAmount)
        if (existing != null && existing.quantity == quantity) {
            return existing.toResponse(groupBuy, quantityAdjusted)
        }
        val participation = existing?.also {
            it.changeQuantity(quantity, groupBuy.price)
        } ?: Participation(
            user = user,
            groupBuy = groupBuy,
            quantity = quantity,
            productAmount = groupBuy.price * quantity,
            feeAmount = 0,
            totalAmount = groupBuy.price * quantity,
        )

        groupBuy.adjustCurrentQuantityBy(quantity - existingQuantity)
        val saved = participationRepository.save(participation)
        roomTransitionAuditService.participationUpserted(
            room = groupBuy,
            participation = saved,
            actor = user,
            beforeQuantity = existingQuantity.takeIf { existing != null },
            beforeAmount = existingAmount,
            requestId = requestId(),
            now = clock.kstNow(),
        )
        return saved.toResponse(groupBuy, quantityAdjusted)
    }

    private fun validateParticipantLimit(
        groupBuyId: Long,
        existing: Participation?,
        openingPolicy: com.moongchijang.domain.organizer.application.OrganizerOpeningPolicy?,
    ) {
        if (existing != null || openingPolicy == null) return

        val occupiedSlots = participationRepository.countByGroupBuy_IdAndStatusNot(groupBuyId, ParticipationStatus.CANCELLED) +
            paymentOrderRepository.countByGroupBuy_IdAndStatus(groupBuyId, PaymentOrderStatus.READY)
        if (occupiedSlots >= openingPolicy.maxParticipants) {
            throw CustomException(
                ErrorCode.GROUPBUY_ROOM_PARTICIPANT_LIMIT_EXCEEDED,
                "방당 참여 인원은 최대 ${openingPolicy.maxParticipants}명입니다.",
            )
        }
    }

    private fun validateNewOrganizerAmountLimit(
        groupBuy: GroupBuy,
        existingQuantity: Int,
        requestedQuantity: Int,
        maxRoomAmount: Int?,
    ) {
        if (maxRoomAmount == null) {
            return
        }
        val resultingQuantity = groupBuy.currentQuantity - existingQuantity + requestedQuantity
        val resultingAmount = resultingQuantity.toLong() * groupBuy.price
        if (resultingAmount > maxRoomAmount) {
            throw CustomException(
                ErrorCode.GROUPBUY_NEW_ORGANIZER_AMOUNT_LIMIT_EXCEEDED,
                "신규 총대의 방당 모집 금액 한도는 ${maxRoomAmount}원입니다.",
            )
        }
    }

    fun cancel(groupBuyId: Long, userId: Long) {
        val groupBuy = findAvailableRoom(groupBuyId)
        val participation = participationRepository.findByUserIdAndGroupBuyId(userId, groupBuyId)
            ?: return

        if (groupBuy.organizer?.id == userId) {
            throw CustomException(ErrorCode.PARTICIPATION_CANCEL_NOT_ALLOWED)
        }

        groupBuy.adjustCurrentQuantityBy(-participation.quantity)
        roomTransitionAuditService.participationCancelled(groupBuy, participation, requestId(), clock.kstNow())
        participationRepository.delete(participation)
    }

    private fun findAvailableRoom(groupBuyId: Long): GroupBuy {
        val groupBuy = groupBuyRepository.findWithLockById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        if (groupBuy.status != GroupBuyStatus.IN_PROGRESS) {
            throw CustomException(ErrorCode.GROUPBUY_NOT_RECRUITING)
        }
        if (groupBuy.isParticipantConfirmationRequested()) {
            throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_IN_PROGRESS)
        }
        if (!groupBuy.deadline.isAfter(clock.kstNow())) {
            throw CustomException(ErrorCode.GROUPBUY_DEADLINE_PASSED)
        }
        return groupBuy
    }

    private fun Participation.toResponse(
        groupBuy: GroupBuy,
        quantityAdjusted: Boolean,
    ) = TogetherBuyParticipationResponse(
        participationId = id,
        userId = requireNotNull(user.id),
        nickname = user.nickname,
        role = if (groupBuy.organizer?.id == user.id) {
            TogetherBuyParticipantRole.ORGANIZER
        } else {
            TogetherBuyParticipantRole.PARTICIPANT
        },
        status = TogetherBuyParticipationStatus.JOINED,
        quantity = quantity,
        productAmount = productAmount,
        confirmationStatus = confirmationStatus.toTogetherBuyConfirmationStatus(),
        quantityAdjusted = quantityAdjusted,
    )

    private fun requestId(): String = MDC.get("traceId") ?: "server-${UUID.randomUUID()}"
}
