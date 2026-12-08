package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.time.LocalDateTime
import java.util.Optional

class TogetherBuyDashboardQueryServiceTest {
    private val groupBuyRepository = mock(GroupBuyRepository::class.java)
    private val participationRepository = mock(ParticipationRepository::class.java)
    private val service = TogetherBuyDashboardQueryService(groupBuyRepository, participationRepository)

    @Test
    fun `활성 참여자는 모집 현황과 확약 상태를 조회한다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        val room = GroupBuyFixture.createGroupBuy(id = 10L, status = GroupBuyStatus.IN_PROGRESS).apply {
            this.organizer = organizer
            minQuantity = 5
            maxQuantity = 10
            currentQuantity = 6
            confirmationDeadline = LocalDateTime.of(2026, 12, 2, 12, 0)
            storeClosedPickupChange = true
        }
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.existsByUserIdAndGroupBuyId(2L, room.id)).thenReturn(true)

        val response = service.getDashboard(room.id, 2L)

        assertThat(response.totalQuantity).isEqualTo(6)
        assertThat(response.remainingQuantity).isEqualTo(4)
        assertThat(response.minimumQuantityMet).isTrue()
        assertThat(response.confirmationRequested).isTrue()
        assertThat(response.pickupScheduleChangeRequired).isTrue()
        assertThat(response.confirmationDeadline).isEqualTo(room.confirmationDeadline)
    }

    @Test
    fun `방 참여자가 아닌 사용자는 모집 현황을 조회할 수 없다`() {
        val room = GroupBuyFixture.createGroupBuy(id = 10L, status = GroupBuyStatus.IN_PROGRESS).apply {
            organizer = UserFixture.createKakaoUser(id = 1L)
        }
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.existsByUserIdAndGroupBuyId(99L, room.id)).thenReturn(false)

        val exception = assertThrows<CustomException> { service.getDashboard(room.id, 99L) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.FORBIDDEN)
    }
}
