package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerSettlementAccount
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface OrganizerSettlementAccountRepository : JpaRepository<OrganizerSettlementAccount, Long> {
    fun existsByBankCodeAndAccountNumberHashAndUserIdNot(bankCode: String, accountNumberHash: String, userId: Long): Boolean
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrganizerSettlementAccount account WHERE account.userId = :userId")
    fun deleteByUserId(@Param("userId") userId: Long): Long
}
