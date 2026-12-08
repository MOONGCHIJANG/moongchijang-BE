package com.moongchijang.domain.groupbuy.application.dto

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.participation.domain.entity.Participation
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class TogetherBuyWaitingResponse(
    val groupBuyId: Long,
    val quantity: Int,
    val amount: Int,
    val pickupDate: LocalDate,
    val pickupTimeStart: LocalTime,
    val pickupTimeEnd: LocalTime,
    val status: GroupBuyStatus,
    val totalQuantity: Int,
    val minQuantity: Int,
    val maxQuantity: Int,
    val pickupScheduleChangeRequired: Boolean,
    val paymentDeadline: LocalDateTime?,
) {
    companion object {
        fun from(groupBuy: GroupBuy, participation: Participation) = TogetherBuyWaitingResponse(
            groupBuy.id, participation.quantity, participation.totalAmount,
            groupBuy.pickupDate, groupBuy.pickupTimeStart, groupBuy.pickupTimeEnd,
            groupBuy.status, groupBuy.currentQuantity, groupBuy.minQuantity ?: groupBuy.targetQuantity,
            groupBuy.maxQuantity, groupBuy.storeClosedPickupChange, groupBuy.paymentDeadline,
        )
    }
}
