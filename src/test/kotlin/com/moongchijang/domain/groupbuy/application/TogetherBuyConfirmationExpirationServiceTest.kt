package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmation
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationHistoryStatus
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationStatus
import com.moongchijang.domain.participation.domain.entity.ParticipationStatus
import com.moongchijang.domain.participation.domain.repository.ParticipationConfirmationRepository
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Optional

class TogetherBuyConfirmationExpirationServiceTest {
    private val groupBuyRepository: GroupBuyRepository = mock(GroupBuyRepository::class.java)
    private val participationConfirmationRepository: ParticipationConfirmationRepository = mock(ParticipationConfirmationRepository::class.java)
    private val clock = Clock.fixed(Instant.parse("2026-06-01T01:00:00Z"), ZoneOffset.UTC)
    private val service = TogetherBuyConfirmationExpirationService(
        groupBuyRepository,
        participationConfirmationRepository,
        clock,
    )

    @Test
    fun `확약 마감이 지난 미응답 참여자는 자동 제외되고 방 수량이 재계산된다`() {
        val room = room()
        val first = confirmation(participation(room, userId = 2L, quantity = 2))
        val second = confirmation(participation(room, userId = 3L, quantity = 1))
        val now = LocalDateTime.of(2026, 6, 1, 10, 0)
        `when`(
            participationConfirmationRepository.findDistinctExpiredGroupBuyIds(
                ParticipationConfirmationHistoryStatus.REQUESTED,
                now,
            ),
        ).thenReturn(listOf(room.id))
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(
            participationConfirmationRepository.findAllExpiredByGroupBuyIdAndStatus(
                room.id,
                ParticipationConfirmationHistoryStatus.REQUESTED,
                now,
            ),
        ).thenReturn(listOf(first, second))

        service.expirePendingConfirmationsAt(now)

        assertThat(room.currentQuantity).isEqualTo(2)
        assertThat(first.participation.status).isEqualTo(ParticipationStatus.CANCELLED)
        assertThat(first.participation.confirmationStatus).isEqualTo(ParticipationConfirmationStatus.AUTO_EXCLUDED)
        assertThat(first.status).isEqualTo(ParticipationConfirmationHistoryStatus.AUTO_EXCLUDED)
        assertThat(second.participation.status).isEqualTo(ParticipationStatus.CANCELLED)
        assertThat(second.status).isEqualTo(ParticipationConfirmationHistoryStatus.AUTO_EXCLUDED)
    }

    @Test
    fun `만료된 확약이 없으면 수량을 변경하지 않는다`() {
        val now = LocalDateTime.of(2026, 6, 1, 10, 0)
        `when`(
            participationConfirmationRepository.findDistinctExpiredGroupBuyIds(
                ParticipationConfirmationHistoryStatus.REQUESTED,
                now,
            ),
        ).thenReturn(emptyList())

        service.expirePendingConfirmationsAt(now)

        org.mockito.Mockito.verifyNoInteractions(groupBuyRepository)
    }

    private fun room(): GroupBuy = GroupBuyFixture.createGroupBuy(
        id = 10L,
        status = GroupBuyStatus.IN_PROGRESS,
        targetQuantity = 5,
        currentQuantity = 5,
        maxQuantity = 10,
    ).apply {
        minQuantity = 5
        confirmationDeadline = LocalDateTime.of(2026, 6, 1, 10, 0)
        organizer = UserFixture.createKakaoUser(id = 1L)
    }

    private fun participation(room: GroupBuy, userId: Long, quantity: Int) = Participation(
        user = UserFixture.createKakaoUser(id = userId),
        groupBuy = room,
        quantity = quantity,
        productAmount = room.price * quantity,
        feeAmount = 0,
        totalAmount = room.price * quantity,
        confirmationStatus = ParticipationConfirmationStatus.REQUESTED,
    ).apply { id = userId * 10 }

    private fun confirmation(participation: Participation) = ParticipationConfirmation(
        participation = participation,
        requestedAt = LocalDateTime.of(2026, 6, 1, 9, 0),
        deadline = LocalDateTime.of(2026, 6, 1, 10, 0),
    )
}
