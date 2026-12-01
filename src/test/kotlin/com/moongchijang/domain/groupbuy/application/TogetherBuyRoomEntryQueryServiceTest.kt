package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomAlternativeAction
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomEntryStatus
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.support.GroupBuyFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Optional

class TogetherBuyRoomEntryQueryServiceTest {
    private val groupBuyRepository = mock(GroupBuyRepository::class.java)
    private val now = LocalDateTime.of(2026, 12, 1, 12, 0)
    private val clock = Clock.fixed(Instant.parse("2026-12-01T03:00:00Z"), ZoneOffset.UTC)
    private val service = TogetherBuyRoomEntryQueryService(groupBuyRepository, clock)

    @Test
    fun `모집 가능한 방은 OPEN 상태이며 대체 행동을 노출하지 않는다`() {
        val room = room()
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))

        val response = service.getEntryStatus(room.id)

        assertThat(response.entryStatus).isEqualTo(TogetherBuyRoomEntryStatus.OPEN)
        assertThat(response.alternativeActions).isEmpty()
    }

    @Test
    fun `최대 수량 도달 방은 FULL 상태와 대체 행동을 반환한다`() {
        val room = room(currentQuantity = 10, maxQuantity = 10)
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))

        val response = service.getEntryStatus(room.id)

        assertThat(response.entryStatus).isEqualTo(TogetherBuyRoomEntryStatus.FULL)
        assertThat(response.alternativeActions).containsExactly(
            TogetherBuyRoomAlternativeAction.CREATE_TOGETHER_BUY,
            TogetherBuyRoomAlternativeAction.BUY_ALONE,
        )
    }

    @Test
    fun `참여 확약이 시작된 방은 PAYMENT_LOCKED 상태를 반환한다`() {
        val room = room().apply { confirmationDeadline = now.plusHours(1) }
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))

        val response = service.getEntryStatus(room.id)

        assertThat(response.entryStatus).isEqualTo(TogetherBuyRoomEntryStatus.PAYMENT_LOCKED)
    }

    @Test
    fun `결제 마감이 경과했지만 스케줄 전이 전인 방은 EXPIRED 상태를 반환한다`() {
        val room = room(deadline = now.minusSeconds(1))
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))

        val response = service.getEntryStatus(room.id)

        assertThat(response.entryStatus).isEqualTo(TogetherBuyRoomEntryStatus.EXPIRED)
    }

    @Test
    fun `자동 종료된 방은 CLOSED 상태를 반환한다`() {
        val room = room(status = GroupBuyStatus.FAILED)
        `when`(groupBuyRepository.findWithStoreById(room.id)).thenReturn(Optional.of(room))

        val response = service.getEntryStatus(room.id)

        assertThat(response.entryStatus).isEqualTo(TogetherBuyRoomEntryStatus.CLOSED)
    }

    private fun room(
        status: GroupBuyStatus = GroupBuyStatus.IN_PROGRESS,
        deadline: LocalDateTime = now.plusDays(1),
        currentQuantity: Int = 3,
        maxQuantity: Int = 10,
    ) = GroupBuyFixture.createGroupBuy(
        id = 1L,
        status = status,
        deadline = deadline,
        currentQuantity = currentQuantity,
        maxQuantity = maxQuantity,
    )
}
