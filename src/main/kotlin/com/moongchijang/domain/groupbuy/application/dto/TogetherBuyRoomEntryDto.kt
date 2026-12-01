package com.moongchijang.domain.groupbuy.application.dto

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import java.time.LocalDateTime

data class TogetherBuyRoomEntryResponse(
    val groupBuyId: Long,
    val entryStatus: TogetherBuyRoomEntryStatus,
    val alternativeActions: List<TogetherBuyRoomAlternativeAction>,
) {
    companion object {
        fun from(groupBuy: GroupBuy, now: LocalDateTime): TogetherBuyRoomEntryResponse {
            val entryStatus = when {
                groupBuy.status in CLOSED_STATUSES -> TogetherBuyRoomEntryStatus.CLOSED
                !groupBuy.deadline.isAfter(now) -> TogetherBuyRoomEntryStatus.EXPIRED
                groupBuy.isParticipantConfirmationRequested() -> TogetherBuyRoomEntryStatus.PAYMENT_LOCKED
                groupBuy.currentQuantity >= groupBuy.maxQuantity -> TogetherBuyRoomEntryStatus.FULL
                else -> TogetherBuyRoomEntryStatus.OPEN
            }

            return TogetherBuyRoomEntryResponse(
                groupBuyId = groupBuy.id,
                entryStatus = entryStatus,
                alternativeActions = if (entryStatus == TogetherBuyRoomEntryStatus.OPEN) {
                    emptyList()
                } else {
                    listOf(
                        TogetherBuyRoomAlternativeAction.CREATE_TOGETHER_BUY,
                        TogetherBuyRoomAlternativeAction.BUY_ALONE,
                    )
                },
            )
        }

        private val CLOSED_STATUSES = setOf(
            GroupBuyStatus.COMPLETED,
            GroupBuyStatus.FAILED,
            GroupBuyStatus.CLOSED,
        )
    }
}

enum class TogetherBuyRoomEntryStatus {
    OPEN,
    FULL,
    PAYMENT_LOCKED,
    EXPIRED,
    CLOSED,
}

enum class TogetherBuyRoomAlternativeAction {
    CREATE_TOGETHER_BUY,
    BUY_ALONE,
}
