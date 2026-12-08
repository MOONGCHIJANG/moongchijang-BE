package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.util.Optional

class TogetherBuyWaitingQueryServiceTest {
    private val groupBuyRepository = mock(GroupBuyRepository::class.java)
    private val participationRepository = mock(ParticipationRepository::class.java)
    private val service = TogetherBuyWaitingQueryService(groupBuyRepository, participationRepository)

    @Test fun `참여자는 자신의 대기 화면을 조회한다`() {
        val room = GroupBuyFixture.createGroupBuy(10L, GroupBuyStatus.IN_PROGRESS).apply {
            minQuantity = 5
            storeClosedPickupChange = true
        }
        val participation = Participation(UserFixture.createKakaoUser(id = 2L), room, quantity = 2, productAmount = 12000, feeAmount = 0, totalAmount = 12000)
        `when`(groupBuyRepository.findWithStoreById(10L)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(2L, 10L)).thenReturn(participation)
        val response = service.getWaiting(10L, 2L)
        assertThat(response.quantity).isEqualTo(2)
        assertThat(response.amount).isEqualTo(12000)
        assertThat(response.totalQuantity).isEqualTo(room.currentQuantity)
        assertThat(response.pickupScheduleChangeRequired).isTrue()
    }

    @Test fun `비참여자는 대기 화면을 조회할 수 없다`() {
        val room = GroupBuyFixture.createGroupBuy(10L, GroupBuyStatus.IN_PROGRESS)
        `when`(groupBuyRepository.findWithStoreById(10L)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(3L, 10L)).thenReturn(null)
        val exception = assertThrows<CustomException> { service.getWaiting(10L, 3L) }
        assertThat(exception.errorCode).isEqualTo(ErrorCode.FORBIDDEN)
    }
}
