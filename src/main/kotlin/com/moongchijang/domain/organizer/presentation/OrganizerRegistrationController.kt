package com.moongchijang.domain.organizer.presentation

import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicyService
import com.moongchijang.domain.organizer.application.OrganizerRegistrationService
import com.moongchijang.domain.organizer.application.dto.OrganizerAccountHolderVerificationRequest
import com.moongchijang.domain.organizer.application.dto.OrganizerAccountHolderVerificationResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerAgreementsUpdateRequest
import com.moongchijang.domain.organizer.application.dto.OrganizerIdentityVerificationRequest
import com.moongchijang.domain.organizer.application.dto.OrganizerIdentityVerificationResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerRegistrationStatusResponse
import com.moongchijang.domain.organizer.application.dto.OrganizerRoomOpeningPolicyResponse
import com.moongchijang.domain.user.domain.entity.UserRole
import com.moongchijang.global.response.ApiResponse
import com.moongchijang.security.authorization.RequireCurrentRole
import com.moongchijang.security.principal.CustomUserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users/me/organizer")
@RequireCurrentRole(UserRole.BUYER)
@Tag(name = "Organizer", description = "총대 등록")
class OrganizerRegistrationController(
    private val organizerRegistrationService: OrganizerRegistrationService,
    private val organizerOpeningPolicyService: OrganizerOpeningPolicyService,
) {

    @GetMapping("/registration")
    @Operation(summary = "총대 등록 상태 조회")
    fun getRegistrationStatus(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<OrganizerRegistrationStatusResponse>> =
        ResponseEntity.ok(ApiResponse.success(organizerRegistrationService.getStatus(principal.id)))

    @PostMapping("/identity-verifications")
    @Operation(summary = "총대 본인인증 결과 등록")
    fun verifyIdentity(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @Valid @RequestBody request: OrganizerIdentityVerificationRequest,
    ): ResponseEntity<ApiResponse<OrganizerIdentityVerificationResponse>> =
        ResponseEntity.ok(ApiResponse.success(organizerRegistrationService.verifyIdentity(principal.id, request.verificationId)))

    @PutMapping("/agreements")
    @Operation(summary = "총대 필수 동의 저장")
    fun updateAgreements(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @Valid @RequestBody request: OrganizerAgreementsUpdateRequest,
    ): ResponseEntity<ApiResponse<OrganizerRegistrationStatusResponse>> =
        ResponseEntity.ok(ApiResponse.success(organizerRegistrationService.updateAgreements(principal.id, request)))

    @GetMapping("/room-opening-policy")
    @Operation(summary = "총대 방 개설 한도 및 이력 조회")
    fun getRoomOpeningPolicy(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<OrganizerRoomOpeningPolicyResponse>> =
        ResponseEntity.ok(ApiResponse.success(organizerOpeningPolicyService.getRoomOpeningPolicy(principal.id)))

    @PostMapping("/account-holder-verification")
    @Operation(summary = "총대 정산 계좌 예금주 확인")
    fun verifyAccountHolder(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @Valid @RequestBody request: OrganizerAccountHolderVerificationRequest,
    ): ResponseEntity<ApiResponse<OrganizerAccountHolderVerificationResponse>> =
        ResponseEntity.ok(ApiResponse.success(organizerRegistrationService.verifyAccountHolder(principal.id, request)))
}
