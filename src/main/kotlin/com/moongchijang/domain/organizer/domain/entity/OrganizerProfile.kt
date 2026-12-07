package com.moongchijang.domain.organizer.domain.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(name = "organizer_profiles")
class OrganizerProfile(
    @Id
    @Column(name = "user_id")
    var userId: Long,

    @Column(name = "completed_rooms_cnt", nullable = false)
    var completedRoomsCount: Int = 0,

    @Column(name = "reported_count", nullable = false)
    var reportedCount: Int = 0,

    @Column(name = "last_completed_at")
    var lastCompletedAt: LocalDateTime? = null,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime,
)
