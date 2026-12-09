package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.organizer.application.dto.OrganizerTransactionHistoryPageResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerTransactionHistorySummaryResponse
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome
import com.moongchijang.domain.organizer.domain.repository.OrganizerTransactionHistoryRepository
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class OrganizerTransactionHistoryQueryService(
    private val organizerTransactionHistoryRepository: OrganizerTransactionHistoryRepository,
) {
    @Transactional(readOnly = true)
    fun getHistory(organizerId: Long, pageable: Pageable): OrganizerTransactionHistoryPageResponse {
        val summary = OrganizerTransactionHistorySummaryResponse(
            organizerUserId = organizerId,
            completedCount = organizerTransactionHistoryRepository.countByOrganizer_IdAndOutcome(organizerId, OrganizerTransactionOutcome.COMPLETED),
            unfulfilledCount = organizerTransactionHistoryRepository.countByOrganizer_IdAndOutcome(organizerId, OrganizerTransactionOutcome.UNFULFILLED),
        )
        return OrganizerTransactionHistoryPageResponse.from(
            organizerTransactionHistoryRepository.findByOrganizer_IdOrderByOccurredAtDescIdDesc(organizerId, pageable),
            summary,
        )
    }
}
