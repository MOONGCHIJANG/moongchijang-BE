package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.organizer.application.dto.OrganizerAccountHolderVerificationRequest
import com.moongchijang.domain.organizer.application.dto.OrganizerAccountHolderVerificationResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerAgreementsUpdateRequest
import com.moongchijang.domain.organizer.application.dto.OrganizerIdentityVerificationResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerRegistrationStatusResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerSettlementAccountSummaryResponse
import com.moongchijang.domain.organizer.application.port.OrganizerVerificationGateway
import com.moongchijang.domain.organizer.domain.entity.OrganizerAgreements
import com.moongchijang.domain.organizer.domain.entity.OrganizerIdentityVerification
import com.moongchijang.domain.organizer.domain.entity.OrganizerSettlementAccount
import com.moongchijang.domain.organizer.domain.repository.OrganizerAgreementsRepository
import com.moongchijang.domain.organizer.domain.repository.OrganizerIdentityVerificationRepository
import com.moongchijang.domain.organizer.domain.repository.OrganizerSettlementAccountRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import com.moongchijang.security.crypto.PersonalInfoManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class OrganizerRegistrationService(
    private val organizerIdentityVerificationRepository: OrganizerIdentityVerificationRepository,
    private val organizerAgreementsRepository: OrganizerAgreementsRepository,
    private val organizerSettlementAccountRepository: OrganizerSettlementAccountRepository,
    private val organizerVerificationGateway: OrganizerVerificationGateway,
    private val personalInfoManager: PersonalInfoManager,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun getStatus(userId: Long): OrganizerRegistrationStatusResponse {
        val identity = organizerIdentityVerificationRepository.findById(userId).orElse(null)
        val agreements = organizerAgreementsRepository.findById(userId).orElse(null)
        val account = organizerSettlementAccountRepository.findById(userId).orElse(null)
        val agreementsCompleted = agreements?.isCompleted() == true

        return OrganizerRegistrationStatusResponse(
            identityVerified = identity != null,
            accountHolderVerified = account != null,
            personalUseAgreed = agreements?.personalUseAgreedAt != null,
            noAdditionalFeeAgreed = agreements?.noAdditionalFeeAgreedAt != null,
            settlementAccountDisclosureAgreed = agreements?.settlementAccountDisclosureAgreedAt != null,
            canOpenTogetherRoom = identity != null && account != null && agreementsCompleted,
            settlementAccount = account?.toSummary(),
        )
    }

    @Transactional
    fun verifyIdentity(userId: Long, verificationId: String): OrganizerIdentityVerificationResponse {
        val identity = organizerVerificationGateway.verifyIdentity(verificationId)
        val now = clock.kstNow()
        val currentVerification = organizerIdentityVerificationRepository.findByUserIdForUpdate(userId).orElse(null)
        if (currentVerification != null &&
            normalizeName(personalInfoManager.decryptSensitiveValue(currentVerification.verifiedNameEncrypted)) != normalizeName(identity.legalName)
        ) {
            organizerSettlementAccountRepository.deleteByUserId(userId)
        }
        val saved = currentVerification?.apply {
            provider = identity.provider
            providerVerificationId = identity.providerVerificationId
            verifiedNameEncrypted = personalInfoManager.encryptSensitiveValue(identity.legalName)
            ciHash = identity.ci?.let(personalInfoManager::hashSensitiveValue)
            verifiedAt = now
        } ?: OrganizerIdentityVerification(
            userId = userId,
            provider = identity.provider,
            providerVerificationId = identity.providerVerificationId,
            verifiedNameEncrypted = personalInfoManager.encryptSensitiveValue(identity.legalName),
            ciHash = identity.ci?.let(personalInfoManager::hashSensitiveValue),
            verifiedAt = now,
        )
        organizerIdentityVerificationRepository.save(saved)

        return OrganizerIdentityVerificationResponse(verified = true, verifiedAt = now)
    }

    @Transactional
    fun updateAgreements(userId: Long, request: OrganizerAgreementsUpdateRequest): OrganizerRegistrationStatusResponse {
        val now = clock.kstNow()
        val agreements = organizerAgreementsRepository.findById(userId).orElse(null)?.apply {
            personalUseAgreedAt = now
            noAdditionalFeeAgreedAt = now
            settlementAccountDisclosureAgreedAt = now
        } ?: OrganizerAgreements(
            userId = userId,
            personalUseAgreedAt = now,
            noAdditionalFeeAgreedAt = now,
            settlementAccountDisclosureAgreedAt = now,
        )
        organizerAgreementsRepository.save(agreements)

        return getStatus(userId)
    }

    @Transactional
    fun verifyAccountHolder(
        userId: Long,
        request: OrganizerAccountHolderVerificationRequest,
    ): OrganizerAccountHolderVerificationResponse {
        val identity = organizerIdentityVerificationRepository.findByUserIdForUpdate(userId).orElseThrow {
            CustomException(ErrorCode.ORGANIZER_IDENTITY_VERIFICATION_REQUIRED)
        }
        val normalizedAccountNumber = request.accountNumber.replace("-", "")
        val accountHolder = organizerVerificationGateway.verifyAccountHolder(request.bankCode, normalizedAccountNumber)
        val verifiedName = personalInfoManager.decryptSensitiveValue(identity.verifiedNameEncrypted)
        if (normalizeName(verifiedName) != normalizeName(accountHolder.accountHolderName)) {
            return OrganizerAccountHolderVerificationResponse(matched = false, settlementAccount = null)
        }

        val now = clock.kstNow()
        val account = organizerSettlementAccountRepository.findById(userId).orElse(null)?.apply {
            bankCode = request.bankCode
            accountNumberEncrypted = personalInfoManager.encryptSensitiveValue(normalizedAccountNumber)
            accountNumberHash = personalInfoManager.hashSensitiveValue(normalizedAccountNumber)
            accountHolderNameEncrypted = personalInfoManager.encryptSensitiveValue(accountHolder.accountHolderName)
            provider = accountHolder.provider
            providerVerificationId = accountHolder.providerVerificationId
            verifiedAt = now
        } ?: OrganizerSettlementAccount(
            userId = userId,
            bankCode = request.bankCode,
            accountNumberEncrypted = personalInfoManager.encryptSensitiveValue(normalizedAccountNumber),
            accountNumberHash = personalInfoManager.hashSensitiveValue(normalizedAccountNumber),
            accountHolderNameEncrypted = personalInfoManager.encryptSensitiveValue(accountHolder.accountHolderName),
            provider = accountHolder.provider,
            providerVerificationId = accountHolder.providerVerificationId,
            verifiedAt = now,
        )
        organizerSettlementAccountRepository.save(account)

        return OrganizerAccountHolderVerificationResponse(matched = true, settlementAccount = account.toSummary())
    }

    private fun OrganizerSettlementAccount.toSummary() = OrganizerSettlementAccountSummaryResponse(
        bankCode = bankCode,
        maskedAccountNumber = maskAccountNumber(personalInfoManager.decryptSensitiveValue(accountNumberEncrypted)),
        maskedAccountHolderName = maskName(personalInfoManager.decryptSensitiveValue(accountHolderNameEncrypted)),
        verifiedAt = verifiedAt,
    )

    private fun normalizeName(value: String): String = value.replace(" ", "").uppercase()

    private fun maskAccountNumber(value: String): String =
        "*".repeat((value.length - 4).coerceAtLeast(0)) + value.takeLast(4)

    private fun maskName(value: String): String =
        value.take(1) + "*".repeat((value.length - 1).coerceAtLeast(0))
}
