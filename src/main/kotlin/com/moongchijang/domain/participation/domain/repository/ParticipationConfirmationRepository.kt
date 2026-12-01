package com.moongchijang.domain.participation.domain.repository

import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmation
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationHistoryStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface ParticipationConfirmationRepository : JpaRepository<ParticipationConfirmation, Long> {
    fun findFirstByParticipationIdAndStatusOrderByIdDesc(
        participationId: Long,
        status: ParticipationConfirmationHistoryStatus,
    ): ParticipationConfirmation?

    @Query(
        """
        select distinct pc.participation.groupBuy.id
        from ParticipationConfirmation pc
        where pc.status = :status
          and pc.deadline <= :now
        """
    )
    fun findDistinctExpiredGroupBuyIds(
        @Param("status") status: ParticipationConfirmationHistoryStatus,
        @Param("now") now: LocalDateTime,
    ): List<Long>

    @Query(
        """
        select pc
        from ParticipationConfirmation pc
        join fetch pc.participation
        where pc.participation.groupBuy.id = :groupBuyId
          and pc.status = :status
          and pc.deadline <= :now
        """
    )
    fun findAllExpiredByGroupBuyIdAndStatus(
        @Param("groupBuyId") groupBuyId: Long,
        @Param("status") status: ParticipationConfirmationHistoryStatus,
        @Param("now") now: LocalDateTime,
    ): List<ParticipationConfirmation>
}
