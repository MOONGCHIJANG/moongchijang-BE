package com.moongchijang.domain.participation.application

import com.moongchijang.domain.groupbuy.domain.repository.SettlementTransferRepository
import com.moongchijang.domain.participation.domain.repository.UnpaidHistoryRepository
import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionReason
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionStatus
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionType
import com.moongchijang.domain.user.domain.repository.UserRepository
import com.moongchijang.domain.user.domain.repository.UserTransactionRestrictionRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.time.LocalDateTime

class UnpaidRestrictionServiceTest {
    private val transferRepository = mock(SettlementTransferRepository::class.java)
    private val unpaidHistoryRepository = mock(UnpaidHistoryRepository::class.java)
    private val restrictionRepository = mock(UserTransactionRestrictionRepository::class.java)
    private val userRepository = mock(UserRepository::class.java)
    private val service = UnpaidRestrictionService(
        transferRepository,
        unpaidHistoryRepository,
        restrictionRepository,
        userRepository,
    )

    @Test
    fun `활성 참여 제한이 있으면 참여를 차단한다`() {
        `when`(restrictionRepository.existsByUser_IdAndRestrictionTypeAndStatus(1L, UserTransactionRestrictionType.PARTICIPATION))
            .thenReturn(true)

        val exception = assertThrows<CustomException> { service.validateParticipationAllowed(1L) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_PARTICIPATION_RESTRICTED)
    }

    @Test
    fun `관리자는 활성 거래 제한을 해제할 수 있다`() {
        val restrictedUser = UserFixture.createKakaoUser(id = 1L)
        val admin = UserFixture.createKakaoUser(id = 99L)
        val restriction = UserTransactionRestriction(
            user = restrictedUser,
            restrictionType = UserTransactionRestrictionType.PARTICIPATION,
            reason = UserTransactionRestrictionReason.UNPAID_THRESHOLD,
            triggeredAt = LocalDateTime.of(2026, 12, 8, 10, 0),
        )
        `when`(restrictionRepository.findByIdForUpdate(10L)).thenReturn(restriction)
        `when`(userRepository.findByIdAndDeletedAtIsNull(99L)).thenReturn(admin)

        service.releaseTransactionRestriction(10L, 99L, "소명 확인", LocalDateTime.of(2026, 12, 8, 12, 0))

        assertThat(restriction.status).isEqualTo(UserTransactionRestrictionStatus.RELEASED)
        assertThat(restriction.releasedBy).isSameAs(admin)
        assertThat(restriction.releaseReason).isEqualTo("소명 확인")
    }
}
