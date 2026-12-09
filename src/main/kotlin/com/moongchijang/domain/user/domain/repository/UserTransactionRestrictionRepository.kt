package com.moongchijang.domain.user.domain.repository

import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionStatus
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface UserTransactionRestrictionRepository : JpaRepository<UserTransactionRestriction, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT restriction FROM UserTransactionRestriction restriction WHERE restriction.id = :restrictionId")
    fun findByIdForUpdate(@Param("restrictionId") restrictionId: Long): UserTransactionRestriction?

    fun existsByUser_IdAndRestrictionTypeAndStatus(
        userId: Long,
        restrictionType: UserTransactionRestrictionType,
        status: UserTransactionRestrictionStatus = UserTransactionRestrictionStatus.ACTIVE,
    ): Boolean
    fun findByUser_IdOrderByTriggeredAtDesc(userId: Long, pageable: Pageable): Page<UserTransactionRestriction>
    fun findByStatusOrderByTriggeredAtDesc(status: UserTransactionRestrictionStatus, pageable: Pageable): Page<UserTransactionRestriction>
}
