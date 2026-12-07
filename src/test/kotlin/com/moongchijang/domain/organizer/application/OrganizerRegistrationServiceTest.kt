package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.organizer.application.dto.OrganizerAccountHolderVerificationRequest
import com.moongchijang.domain.organizer.application.port.OrganizerVerificationGateway
import com.moongchijang.domain.organizer.application.port.VerifiedOrganizerAccountHolder
import com.moongchijang.domain.organizer.application.port.VerifiedOrganizerIdentity
import com.moongchijang.domain.organizer.domain.entity.OrganizerAgreements
import com.moongchijang.domain.organizer.domain.entity.OrganizerIdentityVerification
import com.moongchijang.domain.organizer.domain.entity.OrganizerSettlementAccount
import com.moongchijang.domain.organizer.domain.repository.OrganizerAgreementsRepository
import com.moongchijang.domain.organizer.domain.repository.OrganizerIdentityVerificationRepository
import com.moongchijang.domain.organizer.domain.repository.OrganizerSettlementAccountRepository
import com.moongchijang.security.crypto.PersonalInfoManager
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class OrganizerRegistrationServiceTest {
    @Mock
    private lateinit var identityVerificationRepository: OrganizerIdentityVerificationRepository

    @Mock
    private lateinit var agreementsRepository: OrganizerAgreementsRepository

    @Mock
    private lateinit var settlementAccountRepository: OrganizerSettlementAccountRepository

    @Mock
    private lateinit var verificationGateway: OrganizerVerificationGateway

    @Mock
    private lateinit var personalInfoManager: PersonalInfoManager

    private val clock = Clock.fixed(Instant.parse("2026-12-07T03:00:00Z"), ZoneOffset.UTC)

    private val service by lazy {
        OrganizerRegistrationService(
            organizerIdentityVerificationRepository = identityVerificationRepository,
            organizerAgreementsRepository = agreementsRepository,
            organizerSettlementAccountRepository = settlementAccountRepository,
            organizerVerificationGateway = verificationGateway,
            personalInfoManager = personalInfoManager,
            clock = clock,
        )
    }

    @Test
    fun `본인인증 결과를 암호화해 저장한다`() {
        `when`(verificationGateway.verifyIdentity("verification-id")).thenReturn(
            VerifiedOrganizerIdentity("DEV", "verification-id", "이준교", "ci-value"),
        )
        `when`(identityVerificationRepository.findByUserIdForUpdate(1L)).thenReturn(Optional.empty())
        `when`(personalInfoManager.encryptSensitiveValue("이준교")).thenReturn("encrypted-name")
        `when`(personalInfoManager.hashSensitiveValue("ci-value")).thenReturn("hashed-ci")

        val response = service.verifyIdentity(1L, "verification-id")

        val captor = ArgumentCaptor.forClass(OrganizerIdentityVerification::class.java)
        verify(identityVerificationRepository).save(captor.capture())
        assertThat(response.verified).isTrue()
        assertThat(captor.value.verifiedNameEncrypted).isEqualTo("encrypted-name")
        assertThat(captor.value.ciHash).isEqualTo("hashed-ci")
    }

    @Test
    fun `인증된 실명과 예금주명이 다르면 계좌를 저장하지 않는다`() {
        val identity = OrganizerIdentityVerification(
            userId = 1L,
            provider = "DEV",
            providerVerificationId = "verification-id",
            verifiedNameEncrypted = "encrypted-name",
            verifiedAt = LocalDateTime.of(2026, 12, 7, 12, 0),
        )
        `when`(identityVerificationRepository.findByUserIdForUpdate(1L)).thenReturn(Optional.of(identity))
        `when`(personalInfoManager.decryptSensitiveValue("encrypted-name")).thenReturn("이준교")
        `when`(verificationGateway.verifyAccountHolder("004", "110000000000")).thenReturn(
            VerifiedOrganizerAccountHolder("DEV", "account-verification-id", "다른 사용자"),
        )

        val response = service.verifyAccountHolder(
            userId = 1L,
            request = OrganizerAccountHolderVerificationRequest("004", "110-000-000000"),
        )

        assertThat(response.matched).isFalse()
        assertThat(response.settlementAccount).isNull()
        verify(settlementAccountRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `본인인증 실명이 변경되면 기존 정산 계좌를 삭제한다`() {
        val currentIdentity = OrganizerIdentityVerification(
            userId = 1L,
            provider = "DEV",
            providerVerificationId = "old-verification-id",
            verifiedNameEncrypted = "old-encrypted-name",
            verifiedAt = LocalDateTime.of(2026, 12, 7, 12, 0),
        )
        `when`(identityVerificationRepository.findByUserIdForUpdate(1L)).thenReturn(Optional.of(currentIdentity))
        `when`(verificationGateway.verifyIdentity("new-verification-id")).thenReturn(
            VerifiedOrganizerIdentity("DEV", "new-verification-id", "테스트 사용자"),
        )
        `when`(personalInfoManager.decryptSensitiveValue("old-encrypted-name")).thenReturn("이준교")
        `when`(personalInfoManager.encryptSensitiveValue("테스트 사용자")).thenReturn("new-encrypted-name")

        service.verifyIdentity(1L, "new-verification-id")

        verify(settlementAccountRepository).deleteByUserId(1L)
    }

    @Test
    fun `등록 요건이 충족되면 방 개설 가능 상태를 반환한다`() {
        val identity = OrganizerIdentityVerification(1L, provider = "DEV", providerVerificationId = "identity", verifiedNameEncrypted = "name", verifiedAt = LocalDateTime.now())
        val agreements = OrganizerAgreements(1L, personalUseAgreedAt = LocalDateTime.now(), noAdditionalFeeAgreedAt = LocalDateTime.now(), settlementAccountDisclosureAgreedAt = LocalDateTime.now())
        val account = OrganizerSettlementAccount(1L, bankCode = "004", accountNumberEncrypted = "number", accountHolderNameEncrypted = "holder", provider = "DEV", providerVerificationId = "account", verifiedAt = LocalDateTime.now())
        `when`(identityVerificationRepository.findById(1L)).thenReturn(Optional.of(identity))
        `when`(agreementsRepository.findById(1L)).thenReturn(Optional.of(agreements))
        `when`(settlementAccountRepository.findById(1L)).thenReturn(Optional.of(account))
        `when`(personalInfoManager.decryptSensitiveValue("number")).thenReturn("110123456789")
        `when`(personalInfoManager.decryptSensitiveValue("holder")).thenReturn("이준교")

        val response = service.getStatus(1L)

        assertThat(response.canOpenTogetherRoom).isTrue()
        assertThat(response.settlementAccount?.maskedAccountNumber).isEqualTo("********6789")
        assertThat(response.settlementAccount?.maskedAccountHolderName).isEqualTo("이**")
    }
}
