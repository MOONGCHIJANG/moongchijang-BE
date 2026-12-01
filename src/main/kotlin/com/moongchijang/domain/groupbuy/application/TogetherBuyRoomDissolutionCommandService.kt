package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomDissolutionResponse
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyCloseReason
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
@Transactional
class TogetherBuyRoomDissolutionCommandService(
    private val groupBuyRepository: GroupBuyRepository,
    private val clock: Clock,
) {
    fun dissolve(groupBuyId: Long, userId: Long): TogetherBuyRoomDissolutionResponse {
        val groupBuy = groupBuyRepository.findWithLockById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }
        val now = clock.kstNow()

        if (groupBuy.organizer?.id != userId) {
            throw CustomException(ErrorCode.FORBIDDEN)
        }
        if (groupBuy.status != GroupBuyStatus.IN_PROGRESS ||
            groupBuy.isParticipantConfirmationRequested() ||
            !groupBuy.deadline.isAfter(now)
        ) {
            throw CustomException(ErrorCode.GROUPBUY_CONFIRMATION_NOT_AVAILABLE)
        }

        groupBuy.closeByOwner(GroupBuyCloseReason.OTHER, null, now)
        return TogetherBuyRoomDissolutionResponse(groupBuy.id, groupBuy.status, requireNotNull(groupBuy.closeRequestedAt))
    }
}
