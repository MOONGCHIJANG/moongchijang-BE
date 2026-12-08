package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionHistory
import org.springframework.data.jpa.repository.JpaRepository

interface OrganizerTransactionHistoryRepository : JpaRepository<OrganizerTransactionHistory, Long> {
    fun existsByGroupBuy_Id(groupBuyId: Long): Boolean
}
