package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.application.dto.OrganizerRoomOpeningPolicyResponse
import com.moongchijang.domain.organizer.domain.entity.OrganizerRoomOpeningBlockReason
import com.moongchijang.domain.organizer.domain.repository.OrganizerProfileRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class OrganizerOpeningPolicy(
    val completedRoomCount: Int,
    val activeRoomCount: Int,
    val maxConcurrentRooms: Int,
    val maxParticipants: Int,
    val maxRoomAmount: Int?,
) {
    val isNewOrganizer: Boolean
        get() = maxRoomAmount != null
}

@Service
@Transactional(readOnly = true)
class OrganizerOpeningPolicyService(
    private val organizerProfileRepository: OrganizerProfileRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val organizerRegistrationService: OrganizerRegistrationService,
    private val organizerPolicyProperties: OrganizerPolicyProperties,
) {
    fun getRoomOpeningPolicy(userId: Long): OrganizerRoomOpeningPolicyResponse {
        val registrationStatus = organizerRegistrationService.getStatus(userId)
        val policy = getPolicy(userId)
        val blockedReason = when {
            !registrationStatus.canOpenTogetherRoom -> OrganizerRoomOpeningBlockReason.REGISTRATION_INCOMPLETE
            policy.activeRoomCount >= policy.maxConcurrentRooms -> OrganizerRoomOpeningBlockReason.ACTIVE_ROOM_LIMIT_EXCEEDED
            else -> null
        }

        return OrganizerRoomOpeningPolicyResponse(
            activeRoomCount = policy.activeRoomCount,
            maxConcurrentRooms = policy.maxConcurrentRooms,
            availableRoomSlots = (policy.maxConcurrentRooms - policy.activeRoomCount).coerceAtLeast(0),
            maxRoomAmount = policy.maxRoomAmount,
            maxParticipants = policy.maxParticipants,
            completedRoomCount = policy.completedRoomCount,
            isNewOrganizer = policy.isNewOrganizer,
            roomOpeningAllowed = blockedReason == null,
            blockedReason = blockedReason,
        )
    }

    fun getPolicy(userId: Long): OrganizerOpeningPolicy {
        val completedRoomCount = organizerProfileRepository.findById(userId)
            .map { it.completedRoomsCount }
            .orElse(0)
        val activeRoomCount = groupBuyRepository.countByOrganizer_IdAndStatusIn(userId, ACTIVE_ROOM_STATUSES)
        val isNewOrganizer = completedRoomCount < organizerPolicyProperties.newOrganizerCompletedRoomThreshold

        return OrganizerOpeningPolicy(
            completedRoomCount = completedRoomCount,
            activeRoomCount = activeRoomCount,
            maxConcurrentRooms = organizerPolicyProperties.maxConcurrentRooms,
            maxParticipants = organizerPolicyProperties.maxParticipants,
            maxRoomAmount = organizerPolicyProperties.newOrganizerMaxRoomAmount.takeIf { isNewOrganizer },
        )
    }

    companion object {
        val ACTIVE_ROOM_STATUSES = setOf(GroupBuyStatus.IN_PROGRESS, GroupBuyStatus.ACHIEVED)
    }
}
