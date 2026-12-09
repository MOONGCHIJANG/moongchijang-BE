package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionHistory
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.repository.query.Param
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome
import java.time.LocalDateTime

interface OrganizerTransactionHistoryRepository : JpaRepository<OrganizerTransactionHistory, Long> {
    @Modifying
    @Query(
        value = """
            INSERT IGNORE INTO organizer_transaction_histories
                (organizer_user_id, group_buy_id, outcome, occurred_at, created_at, updated_at)
            VALUES (:organizerId, :groupBuyId, :outcome, :occurredAt, :occurredAt, :occurredAt)
        """,
        nativeQuery = true,
    )
    fun insertIgnore(
        @Param("organizerId") organizerId: Long,
        @Param("groupBuyId") groupBuyId: Long,
        @Param("outcome") outcome: String,
        @Param("occurredAt") occurredAt: LocalDateTime,
    ): Int

    fun findByOrganizer_IdOrderByOccurredAtDescIdDesc(organizerId: Long, pageable: Pageable): Page<OrganizerTransactionHistory>
    fun countByOrganizer_IdAndOutcome(organizerId: Long, outcome: OrganizerTransactionOutcome): Long
}
