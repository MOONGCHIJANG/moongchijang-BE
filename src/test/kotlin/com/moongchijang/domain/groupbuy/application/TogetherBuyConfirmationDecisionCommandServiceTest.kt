package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationDecisionRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationStatus
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationStatus
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmation
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationHistoryStatus
import com.moongchijang.domain.participation.domain.entity.ParticipationConfirmationStatus
import com.moongchijang.domain.participation.domain.entity.ParticipationStatus
import com.moongchijang.domain.participation.domain.repository.ParticipationConfirmationRepository
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Optional

class TogetherBuyConfirmationDecisionCommandServiceTest {
    private val groupBuyRepository: GroupBuyRepository = mock(GroupBuyRepository::class.java)
    private val participationRepository: ParticipationRepository = mock(ParticipationRepository::class.java)
    private val participationConfirmationRepository: ParticipationConfirmationRepository = mock(ParticipationConfirmationRepository::class.java)
    private val clock = Clock.fixed(Instant.parse("2026-06-01T01:00:00Z"), ZoneOffset.UTC)
    private val service = TogetherBuyConfirmationDecisionCommandService(
        groupBuyRepository,
        participationRepository,
        participationConfirmationRepository,
        clock,
    )

    @Test
    fun `참여자는 마감 전 최종 확약을 완료할 수 있다`() {
        val room = room()
        val participant = participation(room)
        val confirmation = confirmation(participant)
        mockRequestedConfirmation(room, participant, confirmation)

        val response = service.decide(room.id, participant.user.id!!, TogetherBuyConfirmationDecisionRequest(confirmed = true))

        assertThat(response.status).isEqualTo(TogetherBuyParticipationStatus.JOINED)
        assertThat(response.confirmationStatus).isEqualTo(TogetherBuyConfirmationStatus.CONFIRMED)
        assertThat(participant.confirmationStatus).isEqualTo(ParticipationConfirmationStatus.CONFIRMED)
        assertThat(participant.confirmedAt).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 0))
        assertThat(confirmation.status).isEqualTo(ParticipationConfirmationHistoryStatus.CONFIRMED)
        assertThat(room.currentQuantity).isEqualTo(5)
        assertThat(response.minimumQuantityMet).isTrue()
    }

    @Test
    fun `참여자는 불참을 선택하면 참여가 취소되고 방 수량이 재계산된다`() {
        val room = room()
        val participant = participation(room, quantity = 2)
        val confirmation = confirmation(participant)
        mockRequestedConfirmation(room, participant, confirmation)

        val response = service.decide(room.id, participant.user.id!!, TogetherBuyConfirmationDecisionRequest(confirmed = false))

        assertThat(response.status).isEqualTo(TogetherBuyParticipationStatus.CANCELLED)
        assertThat(response.confirmationStatus).isEqualTo(TogetherBuyConfirmationStatus.DECLINED)
        assertThat(participant.status).isEqualTo(ParticipationStatus.CANCELLED)
        assertThat(participant.confirmationStatus).isEqualTo(ParticipationConfirmationStatus.DECLINED)
        assertThat(confirmation.status).isEqualTo(ParticipationConfirmationHistoryStatus.DECLINED)
        assertThat(room.currentQuantity).isEqualTo(3)
        assertThat(response.minimumQuantityMet).isFalse()
    }

    @Test
    fun `확약 마감 후에는 응답할 수 없다`() {
        val room = room().apply { confirmationDeadline = LocalDateTime.of(2026, 6, 1, 10, 0) }
        val participant = participation(room)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))

        val exception = assertThrows<CustomException> {
            service.decide(room.id, participant.user.id!!, TogetherBuyConfirmationDecisionRequest(confirmed = true))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_CONFIRMATION_EXPIRED)
    }

    @Test
    fun `확약 요청을 받지 않은 참여자는 응답할 수 없다`() {
        val room = room()
        val participant = participation(room).apply { confirmationStatus = ParticipationConfirmationStatus.NOT_REQUESTED }
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(participant.user.id!!, room.id)).thenReturn(participant)
        `when`(
            participationConfirmationRepository.findFirstByParticipationIdAndStatusOrderByIdDesc(
                participant.id,
                ParticipationConfirmationHistoryStatus.REQUESTED,
            ),
        ).thenReturn(null)

        val exception = assertThrows<CustomException> {
            service.decide(room.id, participant.user.id!!, TogetherBuyConfirmationDecisionRequest(confirmed = true))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_CONFIRMATION_RESPONSE_NOT_AVAILABLE)
    }

    private fun mockRequestedConfirmation(
        room: GroupBuy,
        participant: Participation,
        confirmation: ParticipationConfirmation,
    ) {
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(participant.user.id!!, room.id)).thenReturn(participant)
        `when`(
            participationConfirmationRepository.findFirstByParticipationIdAndStatusOrderByIdDesc(
                participant.id,
                ParticipationConfirmationHistoryStatus.REQUESTED,
            ),
        ).thenReturn(confirmation)
    }

    private fun room(): GroupBuy = GroupBuyFixture.createGroupBuy(
        id = 10L,
        status = GroupBuyStatus.IN_PROGRESS,
        deadline = LocalDateTime.of(2026, 6, 2, 10, 0),
        targetQuantity = 5,
        currentQuantity = 5,
        maxQuantity = 10,
    ).apply {
        minQuantity = 5
        confirmationDeadline = LocalDateTime.of(2026, 6, 1, 11, 0)
        organizer = UserFixture.createKakaoUser(id = 1L)
    }

    private fun participation(room: GroupBuy, quantity: Int = 2): Participation = Participation(
        user = UserFixture.createKakaoUser(id = 2L),
        groupBuy = room,
        quantity = quantity,
        productAmount = room.price * quantity,
        feeAmount = 0,
        totalAmount = room.price * quantity,
        confirmationStatus = ParticipationConfirmationStatus.REQUESTED,
    ).apply { id = 20L }

    private fun confirmation(participation: Participation) = ParticipationConfirmation(
        participation = participation,
        requestedAt = LocalDateTime.of(2026, 6, 1, 9, 0),
        deadline = LocalDateTime.of(2026, 6, 1, 11, 0),
    ).apply { id = 30L }
}
