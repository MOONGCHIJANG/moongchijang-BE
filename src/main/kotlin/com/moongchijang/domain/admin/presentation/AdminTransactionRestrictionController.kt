package com.moongchijang.domain.admin.presentation

import com.moongchijang.domain.admin.application.dto.transaction.AdminTransactionRestrictionReleaseRequest
import com.moongchijang.domain.participation.application.UnpaidRestrictionService
import com.moongchijang.domain.user.domain.entity.UserRole
import com.moongchijang.global.response.ApiResponse
import com.moongchijang.global.time.utcNow
import com.moongchijang.security.authorization.RequireCurrentRole
import com.moongchijang.security.principal.CustomUserPrincipal
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Clock

@RestController
@RequestMapping("/api/v1/admin")
@RequireCurrentRole(UserRole.ADMIN)
@Tag(name = "Admin", description = "운영자 관리")
class AdminTransactionRestrictionController(
    private val unpaidRestrictionService: UnpaidRestrictionService,
    private val clock: Clock,
) {
    @PatchMapping("/settlement-transfers/{settlementTransferId}/unpaid")
    fun markUnpaid(
        @PathVariable settlementTransferId: Long,
    ): ResponseEntity<ApiResponse<Nothing>> {
        unpaidRestrictionService.recordUnpaid(settlementTransferId, clock.utcNow())
        return ResponseEntity.ok(ApiResponse.success())
    }

    @PatchMapping("/transaction-restrictions/{restrictionId}/release")
    fun releaseTransactionRestriction(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @PathVariable restrictionId: Long,
        @Valid @RequestBody request: AdminTransactionRestrictionReleaseRequest,
    ): ResponseEntity<ApiResponse<Nothing>> {
        unpaidRestrictionService.releaseParticipationRestriction(
            restrictionId = restrictionId,
            adminUserId = principal.id,
            reason = request.reason.trim(),
            releasedAt = clock.utcNow(),
        )
        return ResponseEntity.ok(ApiResponse.success())
    }
}
