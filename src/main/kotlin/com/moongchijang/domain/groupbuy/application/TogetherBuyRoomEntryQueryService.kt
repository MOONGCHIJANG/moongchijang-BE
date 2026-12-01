package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomEntryResponse
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
@Transactional(readOnly = true)
class TogetherBuyRoomEntryQueryService(
    private val groupBuyRepository: GroupBuyRepository,
    private val clock: Clock,
) {
    fun getEntryStatus(groupBuyId: Long): TogetherBuyRoomEntryResponse {
        val groupBuy = groupBuyRepository.findWithStoreById(groupBuyId)
            .orElseThrow { CustomException(ErrorCode.GROUPBUY_NOT_FOUND) }

        return TogetherBuyRoomEntryResponse.from(groupBuy, clock.kstNow())
    }
}
