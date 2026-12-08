package com.moongchijang.domain.groupbuy.application.dto

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import java.time.LocalDateTime

data class TogetherBuyDashboardResponse(
    val groupBuyId: Long,
    val organizerUserId: Long,
    val totalQuantity: Int,
    val minQuantity: Int,
    val maxQuantity: Int,
    val remainingQuantity: Int,
    val minimumQuantityMet: Boolean,
    val confirmationRequested: Boolean,
    val pickupScheduleChangeRequired: Boolean,
    val confirmationDeadline: LocalDateTime?,
    val paymentDeadline: LocalDateTime?,
)

fun GroupBuy.toTogetherBuyDashboardResponse(): TogetherBuyDashboardResponse {
    val minimumQuantity = minQuantity ?: targetQuantity
    return TogetherBuyDashboardResponse(
        groupBuyId = id,
        organizerUserId = requireNotNull(organizer?.id),
        totalQuantity = currentQuantity,
        minQuantity = minimumQuantity,
        maxQuantity = maxQuantity,
        remainingQuantity = maxQuantity - currentQuantity,
        minimumQuantityMet = currentQuantity >= minimumQuantity,
        confirmationRequested = isParticipantConfirmationRequested(),
        pickupScheduleChangeRequired = storeClosedPickupChange,
        confirmationDeadline = confirmationDeadline,
        paymentDeadline = paymentDeadline,
    )
}
