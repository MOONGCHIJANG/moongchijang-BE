package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyWaitingResponse
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class TogetherBuyWaitingQueryService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
) {
    fun getWaiting(groupBuyId: Long, userId: Long): TogetherBuyWaitingResponse {
        val groupBuy = groupBuyRepository.findWithStoreById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        val participation = participationRepository.findByUserIdAndGroupBuyId(userId, groupBuyId)
            ?: throw CustomException(ErrorCode.FORBIDDEN)
        return TogetherBuyWaitingResponse.from(groupBuy, participation)
    }
}
