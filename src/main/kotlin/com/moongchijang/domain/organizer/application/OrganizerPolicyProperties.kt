package com.moongchijang.domain.organizer.application

import jakarta.validation.constraints.Min
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

@Validated
@ConfigurationProperties(prefix = "organizer.policy")
data class OrganizerPolicyProperties(
    @field:Min(1)
    val newOrganizerCompletedRoomThreshold: Int = 3,

    @field:Min(1)
    val newOrganizerMaxRoomAmount: Int = 500_000,

    @field:Min(1)
    val maxConcurrentRooms: Int = 5,

    @field:Min(1)
    val maxParticipants: Int = 10,

    @field:Min(1)
    val rapidRoomCreationLimit: Int = 3,

    @field:Min(1)
    val rapidRoomCreationWindowHours: Long = 24,
)
