package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyDashboardResponse
import com.moongchijang.domain.groupbuy.application.dto.toTogetherBuyDashboardResponse
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class TogetherBuyDashboardQueryService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
) {
    fun getDashboard(groupBuyId: Long, userId: Long): TogetherBuyDashboardResponse {
        val groupBuy = groupBuyRepository.findWithStoreById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        val organizerId = groupBuy.organizer?.id
            ?: throw CustomException(ErrorCode.GROUPBUY_NOT_FOUND)
        val isParticipant = participationRepository.existsByUserIdAndGroupBuyId(userId, groupBuyId)

        if (organizerId != userId && !isParticipant) {
            throw CustomException(ErrorCode.FORBIDDEN)
        }

        return groupBuy.toTogetherBuyDashboardResponse()
    }
}
