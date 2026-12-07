package com.moongchijang.domain.organizer.infrastructure

import com.moongchijang.domain.organizer.application.port.OrganizerVerificationGateway
import com.moongchijang.domain.organizer.application.port.VerifiedOrganizerAccountHolder
import com.moongchijang.domain.organizer.application.port.VerifiedOrganizerIdentity
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("!local & !dev & !local-demo")
class UnavailableOrganizerVerificationGateway : OrganizerVerificationGateway {
    override fun verifyIdentity(verificationId: String): VerifiedOrganizerIdentity = unavailable()

    override fun verifyAccountHolder(bankCode: String, accountNumber: String): VerifiedOrganizerAccountHolder = unavailable()

    private fun <T> unavailable(): T =
        throw CustomException(ErrorCode.ORGANIZER_VERIFICATION_PROVIDER_UNAVAILABLE)
}
