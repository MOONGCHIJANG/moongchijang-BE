package com.moongchijang.domain.organizer.application.dto

import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionHistory
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome
import org.springframework.data.domain.Page
import java.time.LocalDateTime

data class OrganizerTransactionHistorySummaryResponse(
    val organizerUserId: Long,
    val completedCount: Long,
    val unfulfilledCount: Long,
)

data class OrganizerTransactionHistoryItemResponse(
    val groupBuyId: Long,
    val productName: String,
    val outcome: OrganizerTransactionOutcome,
    val occurredAt: LocalDateTime,
) {
    companion object {
        fun from(history: OrganizerTransactionHistory) = OrganizerTransactionHistoryItemResponse(
            groupBuyId = history.groupBuy.id,
            productName = history.groupBuy.productName,
            outcome = history.outcome,
            occurredAt = history.occurredAt,
        )
    }
}

data class OrganizerTransactionHistoryPageResponse(
    val summary: OrganizerTransactionHistorySummaryResponse,
    val content: List<OrganizerTransactionHistoryItemResponse>,
    val totalElements: Long,
    val totalPages: Int,
    val number: Int,
    val size: Int,
) {
    companion object {
        fun from(page: Page<OrganizerTransactionHistory>, summary: OrganizerTransactionHistorySummaryResponse) =
            OrganizerTransactionHistoryPageResponse(
                summary = summary,
                content = page.content.map(OrganizerTransactionHistoryItemResponse::from),
                totalElements = page.totalElements,
                totalPages = page.totalPages,
                number = page.number,
                size = page.size,
            )
    }
}
