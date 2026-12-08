package com.moongchijang.domain.organizer.presentation

import com.moongchijang.domain.organizer.application.OrganizerTransactionHistoryQueryService
import com.moongchijang.domain.organizer.application.dto.OrganizerTransactionHistoryPageResponse
import com.moongchijang.domain.user.domain.entity.UserRole
import com.moongchijang.global.response.ApiResponse
import com.moongchijang.security.authorization.RequireCurrentRole
import org.springframework.data.domain.Pageable
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/organizers")
@RequireCurrentRole(UserRole.BUYER)
class OrganizerTransactionHistoryController(
    private val organizerTransactionHistoryQueryService: OrganizerTransactionHistoryQueryService,
) {
    @GetMapping("/{organizerId}/transaction-history")
    fun getHistory(
        @PathVariable organizerId: Long,
        pageable: Pageable,
    ): ResponseEntity<ApiResponse<OrganizerTransactionHistoryPageResponse>> =
        ResponseEntity.ok(ApiResponse.success(organizerTransactionHistoryQueryService.getHistory(organizerId, pageable)))
}
