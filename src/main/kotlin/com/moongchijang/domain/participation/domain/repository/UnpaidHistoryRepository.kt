package com.moongchijang.domain.participation.domain.repository

import com.moongchijang.domain.participation.domain.entity.UnpaidHistory
import org.springframework.data.jpa.repository.JpaRepository

interface UnpaidHistoryRepository : JpaRepository<UnpaidHistory, Long> {
    fun countByUser_Id(userId: Long): Long

    fun existsBySettlementTransfer_Id(settlementTransferId: Long): Boolean
}
