package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.domain.entity.OrganizerSettlementAccount
import com.moongchijang.domain.organizer.domain.repository.OrganizerSettlementAccountRepository
import com.moongchijang.domain.user.domain.entity.UserTransactionRestriction
import com.moongchijang.domain.user.domain.entity.UserTransactionRestrictionReason
import com.moongchijang.domain.user.domain.repository.UserTransactionRestrictionRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.time.LocalDateTime
import java.util.Optional

class OrganizerRiskHoldServiceTest {
    private val accountRepository = mock(OrganizerSettlementAccountRepository::class.java)
    private val groupBuyRepository = mock(GroupBuyRepository::class.java)
    private val restrictionRepository = mock(UserTransactionRestrictionRepository::class.java)
    private val commandService = mock(OrganizerRiskHoldCommandService::class.java)
    private val service = OrganizerRiskHoldService(
        accountRepository,
        groupBuyRepository,
        restrictionRepository,
        commandService,
        OrganizerPolicyProperties(),
    )

    @Test
    fun `다른 총대와 동일 계좌면 방 개설 보류를 생성한다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        `when`(accountRepository.findById(1L)).thenReturn(Optional.of(account(1L)))
        `when`(accountRepository.existsByBankCodeAndAccountNumberHashAndUserIdNot("004", "account-hash", 1L)).thenReturn(true)

        val exception = assertThrows<CustomException> {
            service.validateRoomOpening(organizer, LocalDateTime.of(2026, 12, 8, 12, 0))
        }

        verify(commandService).create(
            organizer,
            UserTransactionRestrictionReason.DUPLICATE_SETTLEMENT_ACCOUNT,
            LocalDateTime.of(2026, 12, 8, 12, 0),
        )
        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ROOM_OPENING_RESTRICTED)
    }

    private fun account(userId: Long) = OrganizerSettlementAccount(
        userId = userId,
        bankCode = "004",
        accountNumberEncrypted = "encrypted",
        accountNumberHash = "account-hash",
        accountHolderNameEncrypted = "holder",
        provider = "DEV",
        providerVerificationId = "verification",
        verifiedAt = LocalDateTime.of(2026, 12, 8, 12, 0),
    )
}
