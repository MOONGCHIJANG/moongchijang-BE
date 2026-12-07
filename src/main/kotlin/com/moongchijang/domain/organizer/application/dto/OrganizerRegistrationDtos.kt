package com.moongchijang.domain.organizer.application.dto

import io.swagger.v3.oas.annotations.media.Schema
import com.moongchijang.domain.organizer.domain.entity.OrganizerRoomOpeningBlockReason
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

data class OrganizerIdentityVerificationRequest(
    @field:NotBlank
    @field:Size(max = 100)
    @field:Schema(description = "본인인증 사업자가 발급한 인증 식별자", example = "dev-identity-jun")
    val verificationId: String,
)

data class OrganizerAgreementsUpdateRequest(
    @field:AssertTrue(message = "본인 소비 목적 동의가 필요합니다.")
    val personalUseAgreed: Boolean,

    @field:AssertTrue(message = "수수료 미수취 동의가 필요합니다.")
    val noAdditionalFeeAgreed: Boolean,

    @field:AssertTrue(message = "정산 계좌 정보 제공 동의가 필요합니다.")
    val settlementAccountDisclosureAgreed: Boolean,
)

data class OrganizerAccountHolderVerificationRequest(
    @field:NotBlank
    @field:Size(max = 20)
    @field:Schema(description = "은행 코드", example = "004")
    val bankCode: String,

    @field:Pattern(regexp = "[0-9-]{6,30}")
    @field:Schema(description = "하이픈을 포함할 수 있는 계좌번호", example = "110-123-456789")
    val accountNumber: String,
)

data class OrganizerRegistrationStatusResponse(
    val identityVerified: Boolean,
    val accountHolderVerified: Boolean,
    val personalUseAgreed: Boolean,
    val noAdditionalFeeAgreed: Boolean,
    val settlementAccountDisclosureAgreed: Boolean,
    val canOpenTogetherRoom: Boolean,
    val settlementAccount: OrganizerSettlementAccountSummaryResponse?,
)

data class OrganizerSettlementAccountSummaryResponse(
    val bankCode: String,
    val maskedAccountNumber: String,
    val maskedAccountHolderName: String,
    val verifiedAt: LocalDateTime,
)

data class OrganizerIdentityVerificationResponse(
    val verified: Boolean,
    val verifiedAt: LocalDateTime,
)

data class OrganizerAccountHolderVerificationResponse(
    val matched: Boolean,
    val settlementAccount: OrganizerSettlementAccountSummaryResponse?,
)

data class OrganizerRoomOpeningPolicyResponse(
    val activeRoomCount: Int,
    val maxConcurrentRooms: Int,
    val availableRoomSlots: Int,
    val maxRoomAmount: Int?,
    val maxParticipants: Int,
    val completedRoomCount: Int,
    val isNewOrganizer: Boolean,
    val roomOpeningAllowed: Boolean,
    val blockedReason: OrganizerRoomOpeningBlockReason?,
)
