package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerIdentityVerification
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.Optional

interface OrganizerIdentityVerificationRepository : JpaRepository<OrganizerIdentityVerification, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT verification FROM OrganizerIdentityVerification verification WHERE verification.userId = :userId")
    fun findByUserIdForUpdate(@Param("userId") userId: Long): Optional<OrganizerIdentityVerification>

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrganizerIdentityVerification verification WHERE verification.userId = :userId")
    fun deleteByUserId(@Param("userId") userId: Long): Long
}
