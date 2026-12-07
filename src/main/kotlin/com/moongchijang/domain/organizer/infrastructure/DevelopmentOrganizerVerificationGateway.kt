package com.moongchijang.domain.organizer.infrastructure

import com.moongchijang.domain.organizer.application.port.OrganizerVerificationGateway
import com.moongchijang.domain.organizer.application.port.VerifiedOrganizerAccountHolder
import com.moongchijang.domain.organizer.application.port.VerifiedOrganizerIdentity
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("local", "dev", "local-demo")
class DevelopmentOrganizerVerificationGateway : OrganizerVerificationGateway {

    override fun verifyIdentity(verificationId: String): VerifiedOrganizerIdentity {
        val legalName = DEV_IDENTITIES[verificationId]
            ?: throw CustomException(ErrorCode.ORGANIZER_VERIFICATION_FAILED)

        return VerifiedOrganizerIdentity(
            provider = PROVIDER,
            providerVerificationId = verificationId,
            legalName = legalName,
            ci = "dev-ci-$verificationId",
        )
    }

    override fun verifyAccountHolder(bankCode: String, accountNumber: String): VerifiedOrganizerAccountHolder {
        require(bankCode.isNotBlank()) { "bankCode must not be blank" }
        val accountHolderName = DEV_ACCOUNT_HOLDERS[accountNumber]
            ?: throw CustomException(ErrorCode.ORGANIZER_VERIFICATION_FAILED)

        return VerifiedOrganizerAccountHolder(
            provider = PROVIDER,
            providerVerificationId = "dev-account-$bankCode-$accountNumber",
            accountHolderName = accountHolderName,
        )
    }

    companion object {
        const val PROVIDER = "DEV"

        private val DEV_IDENTITIES = mapOf(
            "dev-identity-jun" to "이준교",
            "dev-identity-user" to "테스트 사용자",
        )

        private val DEV_ACCOUNT_HOLDERS = mapOf(
            "110123456789" to "이준교",
            "110987654321" to "테스트 사용자",
            "110000000000" to "다른 사용자",
        )
    }
}
