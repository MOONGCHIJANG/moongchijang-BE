package com.moongchijang.domain.organizer.application.port

data class VerifiedOrganizerIdentity(
    val provider: String,
    val providerVerificationId: String,
    val legalName: String,
    val ci: String? = null,
)

data class VerifiedOrganizerAccountHolder(
    val provider: String,
    val providerVerificationId: String,
    val accountHolderName: String,
)

interface OrganizerVerificationGateway {
    fun verifyIdentity(verificationId: String): VerifiedOrganizerIdentity

    fun verifyAccountHolder(bankCode: String, accountNumber: String): VerifiedOrganizerAccountHolder
}
