package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome
import com.moongchijang.domain.organizer.domain.repository.OrganizerTransactionHistoryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class OrganizerTransactionHistoryCommandService(
    private val organizerTransactionHistoryRepository: OrganizerTransactionHistoryRepository,
) {
    @Transactional
    fun record(
        groupBuy: GroupBuy,
        outcome: OrganizerTransactionOutcome,
        occurredAt: LocalDateTime,
    ) {
        val organizerId = groupBuy.organizer?.id ?: return
        organizerTransactionHistoryRepository.insertIgnore(
            organizerId = organizerId,
            groupBuyId = groupBuy.id,
            outcome = outcome.name,
            occurredAt = occurredAt,
        )
    }
}
