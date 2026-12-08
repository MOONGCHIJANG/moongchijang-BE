package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionHistory
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome

interface OrganizerTransactionHistoryRepository : JpaRepository<OrganizerTransactionHistory, Long> {
    fun existsByGroupBuy_Id(groupBuyId: Long): Boolean
    fun findByOrganizer_IdOrderByOccurredAtDesc(organizerId: Long, pageable: Pageable): Page<OrganizerTransactionHistory>
    fun countByOrganizer_IdAndOutcome(organizerId: Long, outcome: OrganizerTransactionOutcome): Long
}
