package com.moongchijang.domain.user.domain.repository

import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionStatus
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionType
import org.springframework.data.jpa.repository.JpaRepository

interface UserTransactionRestrictionRepository : JpaRepository<UserTransactionRestriction, Long> {
    fun existsByUser_IdAndRestrictionTypeAndStatus(
        userId: Long,
        restrictionType: UserTransactionRestrictionType,
        status: UserTransactionRestrictionStatus = UserTransactionRestrictionStatus.ACTIVE,
    ): Boolean
}
