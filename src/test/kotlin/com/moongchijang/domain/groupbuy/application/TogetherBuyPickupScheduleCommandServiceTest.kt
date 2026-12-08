package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyPickupScheduleChangeRequest
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.store.application.StorePickupPolicyService
import com.moongchijang.domain.store.application.dto.StorePickupAvailabilityResponse
import com.moongchijang.domain.store.application.dto.StorePickupDateAvailabilityResponse
import com.moongchijang.domain.store.application.dto.StorePickupSlotAvailabilityResponse
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Optional

class TogetherBuyPickupScheduleCommandServiceTest {
    private val groupBuyRepository = mock(GroupBuyRepository::class.java)
    private val pickupPolicyService = mock(StorePickupPolicyService::class.java)
    private val now = LocalDateTime.of(2026, 12, 1, 10, 0)
    private val service = TogetherBuyPickupScheduleCommandService(
        groupBuyRepository,
        pickupPolicyService,
        Clock.fixed(now.atZone(ZoneId.of("Asia/Seoul")).toInstant(), ZoneId.of("Asia/Seoul")),
    )

    @Test
    fun `총대가 선택 가능한 픽업 일시로 변경하면 결제 마감도 갱신된다`() {
        val room = room().apply { storeClosedPickupChange = true }
        val newDate = LocalDate.of(2026, 12, 5)
        val paymentDeadline = LocalDateTime.of(2026, 12, 3, 23, 59)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(pickupPolicyService.getAvailability(room.store.id, newDate, newDate))
            .thenReturn(availability(newDate, paymentDeadline))

        val response = service.change(room.id, 1L, request(newDate))

        assertThat(response.pickup.date).isEqualTo(newDate)
        assertThat(response.pickup.slotStart).isEqualTo(LocalTime.of(16, 0))
        assertThat(response.paymentDeadline).isEqualTo(paymentDeadline)
        assertThat(room.deadline).isEqualTo(paymentDeadline)
        assertThat(room.paymentDeadline).isEqualTo(paymentDeadline)
        assertThat(room.storeClosedPickupChange).isFalse()
    }

    @Test
    fun `총대가 아니면 픽업 일시를 변경할 수 없다`() {
        val room = room()
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))

        val exception = assertThrows<CustomException> { service.change(room.id, 2L, request()) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.FORBIDDEN)
    }

    @Test
    fun `선택할 수 없는 픽업 시간대면 변경할 수 없다`() {
        val room = room()
        val date = LocalDate.of(2026, 12, 5)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(pickupPolicyService.getAvailability(room.store.id, date, date))
            .thenReturn(availability(date, LocalDateTime.of(2026, 12, 3, 23, 59), slotSelectable = false))

        val exception = assertThrows<CustomException> { service.change(room.id, 1L, request(date)) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ROOM_PICKUP_NOT_AVAILABLE)
    }

    private fun room() = GroupBuyFixture.createGroupBuy(
        id = 10L,
        status = GroupBuyStatus.IN_PROGRESS,
        deadline = now.plusDays(2),
    ).apply {
        organizer = UserFixture.createKakaoUser(id = 1L)
    }

    private fun request(date: LocalDate = LocalDate.of(2026, 12, 5)) = TogetherBuyPickupScheduleChangeRequest(
        pickupDate = date,
        pickupSlotStart = LocalTime.of(16, 0),
        pickupSlotEnd = LocalTime.of(17, 0),
    )

    private fun availability(
        date: LocalDate,
        paymentDeadline: LocalDateTime,
        slotSelectable: Boolean = true,
    ) = StorePickupAvailabilityResponse(
        storeId = 1L,
        preparationDays = 2,
        maxAdvanceDays = 14,
        dates = listOf(
            StorePickupDateAvailabilityResponse(
                date = date,
                selectable = slotSelectable,
                unavailableReason = null,
                paymentDeadline = paymentDeadline,
                sameDayPaymentWarning = false,
                slots = listOf(
                    StorePickupSlotAvailabilityResponse(
                        startTime = LocalTime.of(16, 0),
                        endTime = LocalTime.of(17, 0),
                        selectable = slotSelectable,
                        unavailableReason = null,
                        remainingQuantity = null,
                    ),
                ),
            ),
        ),
    )
}
