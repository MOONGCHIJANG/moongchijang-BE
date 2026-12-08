package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionReason
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionType
import com.moongchijang.domain.user.domain.repository.UserTransactionRestrictionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class OrganizerRiskHoldCommandService(
    private val userTransactionRestrictionRepository: UserTransactionRestrictionRepository,
) {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun create(organizer: User, reason: UserTransactionRestrictionReason, triggeredAt: LocalDateTime) {
        userTransactionRestrictionRepository.save(
            UserTransactionRestriction(
                user = organizer,
                restrictionType = UserTransactionRestrictionType.ROOM_OPENING,
                reason = reason,
                triggeredAt = triggeredAt,
            ),
        )
    }
}
