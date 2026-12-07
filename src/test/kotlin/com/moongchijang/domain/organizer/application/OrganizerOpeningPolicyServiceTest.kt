package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.application.dto.OrganizerRegistrationStatusResponse
import com.moongchijang.domain.organizer.domain.entity.OrganizerRoomOpeningBlockReason
import com.moongchijang.domain.organizer.domain.repository.OrganizerProfileRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class OrganizerOpeningPolicyServiceTest {
    @Mock
    private lateinit var organizerProfileRepository: OrganizerProfileRepository

    @Mock
    private lateinit var groupBuyRepository: GroupBuyRepository

    @Mock
    private lateinit var organizerRegistrationService: OrganizerRegistrationService

    private val service by lazy {
        OrganizerOpeningPolicyService(
            organizerProfileRepository = organizerProfileRepository,
            groupBuyRepository = groupBuyRepository,
            organizerRegistrationService = organizerRegistrationService,
            organizerPolicyProperties = OrganizerPolicyProperties(),
        )
    }

    @Test
    fun `완료 이력이 기준 미만이면 신규 총대 금액 한도를 반환한다`() {
        `when`(organizerProfileRepository.findById(1L)).thenReturn(Optional.empty())
        `when`(groupBuyRepository.countByOrganizer_IdAndStatusIn(1L, OrganizerOpeningPolicyService.ACTIVE_ROOM_STATUSES)).thenReturn(2)

        val policy = service.getPolicy(1L)

        assertThat(policy.isNewOrganizer).isTrue()
        assertThat(policy.maxRoomAmount).isEqualTo(500_000)
        assertThat(policy.activeRoomCount).isEqualTo(2)
    }

    @Test
    fun `등록 미완료면 방 개설 제한 사유를 반환한다`() {
        `when`(organizerProfileRepository.findById(1L)).thenReturn(Optional.empty())
        `when`(groupBuyRepository.countByOrganizer_IdAndStatusIn(1L, OrganizerOpeningPolicyService.ACTIVE_ROOM_STATUSES)).thenReturn(0)
        `when`(organizerRegistrationService.getStatus(1L)).thenReturn(registrationStatus(canOpenTogetherRoom = false))

        val response = service.getRoomOpeningPolicy(1L)

        assertThat(response.roomOpeningAllowed).isFalse()
        assertThat(response.blockedReason).isEqualTo(OrganizerRoomOpeningBlockReason.REGISTRATION_INCOMPLETE)
        assertThat(response.availableRoomSlots).isEqualTo(5)
    }

    @Test
    fun `동시 진행 방 한도를 넘으면 제한 사유를 반환한다`() {
        `when`(organizerProfileRepository.findById(1L)).thenReturn(Optional.empty())
        `when`(groupBuyRepository.countByOrganizer_IdAndStatusIn(1L, OrganizerOpeningPolicyService.ACTIVE_ROOM_STATUSES)).thenReturn(5)
        `when`(organizerRegistrationService.getStatus(1L)).thenReturn(registrationStatus())

        val response = service.getRoomOpeningPolicy(1L)

        assertThat(response.roomOpeningAllowed).isFalse()
        assertThat(response.blockedReason).isEqualTo(OrganizerRoomOpeningBlockReason.ACTIVE_ROOM_LIMIT_EXCEEDED)
        assertThat(response.availableRoomSlots).isZero()
    }

    private fun registrationStatus(canOpenTogetherRoom: Boolean = true) = OrganizerRegistrationStatusResponse(
        identityVerified = true,
        accountHolderVerified = true,
        personalUseAgreed = true,
        noAdditionalFeeAgreed = true,
        settlementAccountDisclosureAgreed = true,
        canOpenTogetherRoom = canOpenTogetherRoom,
        settlementAccount = null,
    )
}
