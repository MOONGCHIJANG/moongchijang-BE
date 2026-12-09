package com.moongchijang.domain.admin.application.dto.transaction

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AdminTransactionRestrictionReleaseRequest(
    @field:NotBlank
    @field:Size(max = 500)
    val reason: String,
)
