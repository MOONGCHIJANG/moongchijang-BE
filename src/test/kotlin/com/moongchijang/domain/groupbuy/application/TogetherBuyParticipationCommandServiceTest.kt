package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipantRole
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationUpsertRequest
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicy
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicyService
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.domain.participation.application.UnpaidRestrictionService
import com.moongchijang.domain.payment.domain.repository.PaymentOrderRepository
import com.moongchijang.domain.user.domain.repository.UserRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Optional

class TogetherBuyParticipationCommandServiceTest {
    private val groupBuyRepository: GroupBuyRepository = mock(GroupBuyRepository::class.java)
    private val participationRepository: ParticipationRepository = mock(ParticipationRepository::class.java)
    private val userRepository: UserRepository = mock(UserRepository::class.java)
    private val organizerOpeningPolicyService: OrganizerOpeningPolicyService = mock(OrganizerOpeningPolicyService::class.java)
    private val paymentOrderRepository: PaymentOrderRepository = mock(PaymentOrderRepository::class.java)
    private val unpaidRestrictionService: UnpaidRestrictionService = mock(UnpaidRestrictionService::class.java)
    private val roomTransitionAuditService: RoomTransitionAuditService = mock(RoomTransitionAuditService::class.java)
    private val clock = Clock.fixed(Instant.parse("2026-06-01T01:00:00Z"), ZoneOffset.UTC)
    private val service = TogetherBuyParticipationCommandService(
        groupBuyRepository = groupBuyRepository,
        participationRepository = participationRepository,
        userRepository = userRepository,
        organizerOpeningPolicyService = organizerOpeningPolicyService,
        paymentOrderRepository = paymentOrderRepository,
        unpaidRestrictionService = unpaidRestrictionService,
        roomTransitionAuditService = roomTransitionAuditService,
        clock = clock,
    )

    @BeforeEach
    fun setUp() {
        `when`(organizerOpeningPolicyService.getPolicy(anyLong())).thenReturn(defaultPolicy())
    }

    @Test
    fun `참여자가 모집 중인 방에 수량을 담으면 참여와 방 합계를 생성한다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room(currentQuantity = 2)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(null)
        `when`(participationRepository.save(any(Participation::class.java))).thenAnswer { invocation ->
            (invocation.arguments[0] as Participation).apply { id = 7L }
        }

        val response = service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 4))

        assertThat(response.participationId).isEqualTo(7L)
        assertThat(response.role).isEqualTo(TogetherBuyParticipantRole.PARTICIPANT)
        assertThat(response.quantity).isEqualTo(4)
        assertThat(response.productAmount).isEqualTo(24_000)
        assertThat(response.quantityAdjusted).isFalse()
        assertThat(room.currentQuantity).isEqualTo(6)
        val captor = ArgumentCaptor.forClass(Participation::class.java)
        verify(participationRepository).save(captor.capture())
        assertThat(captor.value.user).isSameAs(user)
        assertThat(captor.value.totalAmount).isEqualTo(24_000)
    }

    @Test
    fun `기존 참여자는 본인 기존 수량을 포함한 잔여 수량만큼 자동 조정된다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room(currentQuantity = 9, maxQuantity = 10)
        val participation = participation(room, user, quantity = 3)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(participation)
        `when`(participationRepository.save(participation)).thenReturn(participation)

        val response = service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 8))

        assertThat(response.quantity).isEqualTo(4)
        assertThat(response.quantityAdjusted).isTrue()
        assertThat(room.currentQuantity).isEqualTo(10)
        assertThat(participation.productAmount).isEqualTo(24_000)
    }

    @Test
    fun `같은 수량 재시도는 참여와 감사 이력을 다시 저장하지 않는다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room(currentQuantity = 6)
        val participation = participation(room, user, quantity = 4)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(participation)

        val response = service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 4))

        assertThat(response.quantity).isEqualTo(4)
        assertThat(room.currentQuantity).isEqualTo(6)
        verify(participationRepository, never()).save(any(Participation::class.java))
        verifyNoInteractions(roomTransitionAuditService)
    }

    @Test
    fun `참여 취소는 참여를 삭제하고 방 합계에서 해당 수량을 뺀다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room(currentQuantity = 6)
        val participation = participation(room, user, quantity = 2)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(participation)

        service.cancel(room.id, user.id!!)

        assertThat(room.currentQuantity).isEqualTo(4)
        verify(participationRepository).delete(participation)
    }

    @Test
    fun `이미 취소된 참여자의 취소 재시도는 수량과 감사 이력을 바꾸지 않는다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room(currentQuantity = 4)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(null)

        service.cancel(room.id, user.id!!)

        assertThat(room.currentQuantity).isEqualTo(4)
        verify(participationRepository, never()).delete(any(Participation::class.java))
        verifyNoInteractions(roomTransitionAuditService)
    }

    @Test
    fun `총대는 참여 취소 API로 방을 나갈 수 없다`() {
        val room = room(currentQuantity = 2)
        val organizer = requireNotNull(room.organizer)
        val participation = participation(room, organizer, quantity = 2)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(participationRepository.findByUserIdAndGroupBuyId(organizer.id!!, room.id)).thenReturn(participation)

        val exception = assertThrows<CustomException> {
            service.cancel(room.id, organizer.id!!)
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.PARTICIPATION_CANCEL_NOT_ALLOWED)
        assertThat(room.currentQuantity).isEqualTo(2)
        verify(participationRepository, never()).delete(participation)
    }

    @Test
    fun `모집 마감된 방에는 참여 수량을 변경할 수 없다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room()
        room.deadline = LocalDateTime.of(2026, 5, 31, 0, 0)
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))

        val exception = assertThrows<CustomException> {
            service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 1))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_DEADLINE_PASSED)
        verify(participationRepository, never()).save(any(Participation::class.java))
    }

    @Test
    fun `최종 확약 요청 중인 방에서는 참여 수량을 변경할 수 없다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room().apply { confirmationDeadline = LocalDateTime.of(2026, 6, 1, 3, 0) }
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))

        val exception = assertThrows<CustomException> {
            service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 1))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_CONFIRMATION_IN_PROGRESS)
        verify(participationRepository, never()).save(any(Participation::class.java))
    }

    @Test
    fun `단독 구매 방에는 총대 외 참여자를 추가할 수 없다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room().apply { isSoloRoom = true }
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(null)

        val exception = assertThrows<CustomException> {
            service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 1))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_NOT_RECRUITING)
    }

    @Test
    fun `방당 참여 인원 한도를 초과하면 새 참여자를 추가할 수 없다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room()
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(null)
        `when`(participationRepository.countByGroupBuy_IdAndStatusNot(room.id, com.moongchijang.domain.participation.domain.entity.ParticipationStatus.CANCELLED)).thenReturn(10L)

        val exception = assertThrows<CustomException> {
            service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 1))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ROOM_PARTICIPANT_LIMIT_EXCEEDED)
        verify(participationRepository, never()).save(any(Participation::class.java))
    }

    @Test
    fun `신규 총대 방의 누적 모집 금액 한도를 초과하면 참여할 수 없다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room(currentQuantity = 4, maxQuantity = 10).apply { price = 6_000 }
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(null)
        `when`(participationRepository.countByGroupBuy_IdAndStatusNot(room.id, com.moongchijang.domain.participation.domain.entity.ParticipationStatus.CANCELLED)).thenReturn(1L)
        `when`(organizerOpeningPolicyService.getPolicy(1L)).thenReturn(defaultPolicy(maxRoomAmount = 30_000))

        val exception = assertThrows<CustomException> {
            service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 2))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_NEW_ORGANIZER_AMOUNT_LIMIT_EXCEEDED)
        verify(participationRepository, never()).save(any(Participation::class.java))
    }

    @Test
    fun `총대가 없는 기존 방은 총대 정책 없이 참여할 수 있다`() {
        val user = UserFixture.createKakaoUser(id = 2L)
        val room = room().apply { organizer = null }
        `when`(groupBuyRepository.findWithLockById(room.id)).thenReturn(Optional.of(room))
        `when`(userRepository.findByIdAndDeletedAtIsNull(user.id!!)).thenReturn(user)
        `when`(participationRepository.findByUserIdAndGroupBuyId(user.id!!, room.id)).thenReturn(null)
        `when`(participationRepository.save(any(Participation::class.java))).thenAnswer { invocation ->
            (invocation.arguments[0] as Participation).apply { id = 7L }
        }

        val response = service.upsert(room.id, user.id!!, TogetherBuyParticipationUpsertRequest(quantity = 1))

        assertThat(response.participationId).isEqualTo(7L)
        verify(organizerOpeningPolicyService, never()).getPolicy(anyLong())
    }

    private fun room(
        currentQuantity: Int = 2,
        maxQuantity: Int = 10,
    ): GroupBuy = GroupBuyFixture.createGroupBuy(
        id = 10L,
        status = GroupBuyStatus.IN_PROGRESS,
        currentQuantity = currentQuantity,
        maxQuantity = maxQuantity,
    ).apply {
        organizer = UserFixture.createKakaoUser(id = 1L)
    }

    private fun participation(room: GroupBuy, user: com.moongchijang.domain.user.domain.entity.User, quantity: Int) =
        Participation(
            user = user,
            groupBuy = room,
            quantity = quantity,
            productAmount = room.price * quantity,
            feeAmount = 0,
            totalAmount = room.price * quantity,
        ).apply { id = 20L }

    private fun defaultPolicy(maxRoomAmount: Int? = 500_000) = OrganizerOpeningPolicy(
        completedRoomCount = 0,
        activeRoomCount = 0,
        maxConcurrentRooms = 5,
        maxParticipants = 10,
        maxRoomAmount = maxRoomAmount,
    )
}
