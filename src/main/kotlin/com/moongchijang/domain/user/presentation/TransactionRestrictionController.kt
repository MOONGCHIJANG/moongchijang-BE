package com.moongchijang.domain.user.presentation

import com.moongchijang.domain.user.application.TransactionRestrictionPageResponse
import com.moongchijang.domain.user.application.TransactionRestrictionQueryService
import com.moongchijang.domain.user.domain.entity.UserRole
import com.moongchijang.global.response.ApiResponse
import com.moongchijang.security.authorization.RequireCurrentRole
import com.moongchijang.security.principal.CustomUserPrincipal
import org.springframework.data.domain.Pageable
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users/me/transaction-restrictions")
@RequireCurrentRole(UserRole.BUYER)
class TransactionRestrictionController(
    private val transactionRestrictionQueryService: TransactionRestrictionQueryService,
) {
    @GetMapping
    fun getMyRestrictions(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        pageable: Pageable,
    ): ResponseEntity<ApiResponse<TransactionRestrictionPageResponse>> =
        ResponseEntity.ok(ApiResponse.success(transactionRestrictionQueryService.getMyRestrictions(principal.id, pageable)))
}
