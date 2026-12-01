package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyPickupResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyPickupScheduleChangeRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyPickupScheduleChangeResponse
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.store.application.StorePickupPolicyService
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
@Transactional
class TogetherBuyPickupScheduleCommandService(
    private val groupBuyRepository: GroupBuyRepository,
    private val storePickupPolicyService: StorePickupPolicyService,
    private val clock: Clock,
) {
    fun change(
        groupBuyId: Long,
        userId: Long,
        request: TogetherBuyPickupScheduleChangeRequest,
    ): TogetherBuyPickupScheduleChangeResponse {
        val groupBuy = groupBuyRepository.findWithLockById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        val now = clock.kstNow()

        if (groupBuy.organizer?.id != userId) {
            throw CustomException(ErrorCode.FORBIDDEN)
        }
        if (groupBuy.status != GroupBuyStatus.IN_PROGRESS ||
            groupBuy.isParticipantConfirmationRequested() ||
            !groupBuy.deadline.isAfter(now)
        ) {
            throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_NOT_AVAILABLE)
        }

        val date = storePickupPolicyService
            .getAvailability(groupBuy.store.id, request.pickupDate, request.pickupDate)
            .dates
            .single()
        val slotIsSelectable = date.selectable && date.slots.any {
            it.selectable &&
                it.startTime == request.pickupSlotStart &&
                it.endTime == request.pickupSlotEnd
        }
        val paymentDeadline = date.paymentDeadline
        if (!slotIsSelectable || paymentDeadline == null) {
            throw CustomException(ErrorCode.GROUPBUY_ROOM_PICKUP_NOT_AVAILABLE)
        }

        groupBuy.changePickupSchedule(
            pickupDate = request.pickupDate,
            pickupTimeStart = request.pickupSlotStart,
            pickupTimeEnd = request.pickupSlotEnd,
            paymentDeadline = paymentDeadline,
        )

        return TogetherBuyPickupScheduleChangeResponse(
            groupBuyId = groupBuy.id,
            pickup = TogetherBuyPickupResponse(
                date = groupBuy.pickupDate,
                slotStart = groupBuy.pickupTimeStart,
                slotEnd = groupBuy.pickupTimeEnd,
                address = groupBuy.pickupLocation,
            ),
            paymentDeadline = paymentDeadline,
        )
    }
}
