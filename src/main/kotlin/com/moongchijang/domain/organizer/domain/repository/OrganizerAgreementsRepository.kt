package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerAgreements
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface OrganizerAgreementsRepository : JpaRepository<OrganizerAgreements, Long> {
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrganizerAgreements agreements WHERE agreements.userId = :userId")
    fun deleteByUserId(@Param("userId") userId: Long): Long
}
