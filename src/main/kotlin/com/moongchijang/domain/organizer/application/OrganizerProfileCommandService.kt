package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.organizer.domain.entity.OrganizerProfile
import com.moongchijang.domain.organizer.domain.repository.OrganizerProfileRepository
import com.moongchijang.domain.user.domain.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class OrganizerProfileCommandService(
    private val organizerProfileRepository: OrganizerProfileRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun recordCompletedRoom(userId: Long, completedAt: LocalDateTime) {
        // 완료 전이와 같은 트랜잭션에서 사용자별 프로필을 잠가 동시 완료 집계를 보존한다.
        userRepository.findWithLockByIdAndDeletedAtIsNull(userId) ?: return

        val profile = organizerProfileRepository.findById(userId).orElse(null)?.apply {
            completedRoomsCount += 1
            lastCompletedAt = completedAt
            updatedAt = completedAt
        } ?: OrganizerProfile(
            userId = userId,
            completedRoomsCount = 1,
            lastCompletedAt = completedAt,
            updatedAt = completedAt,
        )
        organizerProfileRepository.save(profile)
    }
}
