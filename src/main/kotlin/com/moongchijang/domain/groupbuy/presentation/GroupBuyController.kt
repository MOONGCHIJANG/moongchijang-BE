package com.moongchijang.domain.groupbuy.presentation

import com.moongchijang.domain.groupbuy.application.GroupBuyService
import com.moongchijang.domain.groupbuy.application.GroupBuyViewerService
import com.moongchijang.domain.groupbuy.application.TogetherBuyParticipationCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyParticipantRosterQueryService
import com.moongchijang.domain.groupbuy.application.TogetherBuyConfirmationCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyConfirmationDecisionCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyDashboardQueryService
import com.moongchijang.domain.groupbuy.application.TogetherBuyRoomCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyPickupScheduleCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyRoomDissolutionCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyWaitingQueryService
import com.moongchijang.domain.groupbuy.application.TogetherBuyRoomEntryQueryService
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyDetailResponse
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyFeedFilter
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyFeedPageResponse
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyFeedRequest
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyProgressItem
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyProgressResponse
import com.moongchijang.domain.groupbuy.application.dto.ShareMetaResponse
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyViewerCountResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomCreateRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomCreatedResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationUpsertRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipantRosterResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationDecisionRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyDashboardResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyPickupScheduleChangeRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyPickupScheduleChangeResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomDissolutionResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyWaitingResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomEntryResponse
import com.moongchijang.domain.store.domain.entity.DistrictType
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.response.ApiResponse
import com.moongchijang.security.principal.CustomUserPrincipal
import com.moongchijang.security.authorization.RequireCurrentRole
import com.moongchijang.domain.user.domain.entity.UserRole
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse as SwaggerApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Pageable
import org.springframework.http.ResponseEntity
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseCookie
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import jakarta.validation.Valid
import java.util.UUID

@RestController
@RequestMapping("/api/v1/group-buys")
@Tag(name = "GroupBuy", description = "공구 피드/상세/달성률")
class GroupBuyController(
    private val groupBuyService: GroupBuyService,
    private val groupBuyViewerService: GroupBuyViewerService,
    private val togetherBuyRoomCommandService: TogetherBuyRoomCommandService,
    private val togetherBuyParticipationCommandService: TogetherBuyParticipationCommandService,
    private val togetherBuyParticipantRosterQueryService: TogetherBuyParticipantRosterQueryService,
    private val togetherBuyConfirmationCommandService: TogetherBuyConfirmationCommandService,
    private val togetherBuyConfirmationDecisionCommandService: TogetherBuyConfirmationDecisionCommandService,
    private val togetherBuyDashboardQueryService: TogetherBuyDashboardQueryService,
    private val togetherBuyPickupScheduleCommandService: TogetherBuyPickupScheduleCommandService,
    private val togetherBuyRoomDissolutionCommandService: TogetherBuyRoomDissolutionCommandService,
    private val togetherBuyWaitingQueryService: TogetherBuyWaitingQueryService,
    private val togetherBuyRoomEntryQueryService: TogetherBuyRoomEntryQueryService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @GetMapping
    @Operation(summary = "공구 탐색/목록 조회")
    @ApiResponses(
        value = [
            SwaggerApiResponse(responseCode = "200", description = "목록 조회 성공"),
            SwaggerApiResponse(
                responseCode = "400",
                description = "잘못된 요청 (지역 필터 10개 초과, ALL+하위 동시 선택 등)",
                content = [Content(schema = Schema(implementation = ApiResponse::class))]
            )
        ]
    )
    fun getFeed(
        @RequestParam(required = false, defaultValue = "ALL")
        filter: GroupBuyFeedFilter,
        @RequestParam(required = false)
        districts: List<DistrictType>?,
        pageable: Pageable
    ): ResponseEntity<ApiResponse<GroupBuyFeedPageResponse>> {
        log.info("[GroupBuyController] 공구 피드 조회 요청 수신: filter={}, districts={}", filter, districts)

        val request = GroupBuyFeedRequest(
            filter = filter,
            districts = districts ?: emptyList(),
        )

        val response = groupBuyService.getFeed(request, pageable)
        log.info("[GroupBuyController] 공구 피드 조회 응답 완료: totalElements={}", response.totalElements)

        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @PostMapping
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 방 생성")
    fun createTogetherBuyRoom(
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @RequestHeader(name = "Idempotency-Key", required = false) idempotencyKey: String?,
        @Valid @RequestBody request: TogetherBuyRoomCreateRequest,
    ): ResponseEntity<ApiResponse<TogetherBuyRoomCreatedResponse>> {
        val response = togetherBuyRoomCommandService.create(principal.id, request, idempotencyKey)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response))
    }

    @PutMapping("/{groupBuyId}/participation")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 참여 수량 담기 또는 변경")
    fun upsertTogetherBuyParticipation(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @Valid @RequestBody request: TogetherBuyParticipationUpsertRequest,
    ): ResponseEntity<ApiResponse<TogetherBuyParticipationResponse>> {
        val response = togetherBuyParticipationCommandService.upsert(groupBuyId, principal.id, request)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @DeleteMapping("/{groupBuyId}/participation")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 참여 취소")
    fun cancelTogetherBuyParticipation(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<Unit>> {
        togetherBuyParticipationCommandService.cancel(groupBuyId, principal.id)
        return ResponseEntity.ok(ApiResponse.success(Unit))
    }

    @GetMapping("/{groupBuyId}/participants")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 방 참여자 목록 조회")
    fun getTogetherBuyParticipantRoster(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<TogetherBuyParticipantRosterResponse>> {
        val response = togetherBuyParticipantRosterQueryService.getRoster(groupBuyId, principal.id)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @PostMapping("/{groupBuyId}/confirmations")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 참여자 최종 확약 요청")
    fun requestTogetherBuyConfirmation(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @RequestBody(required = false) request: TogetherBuyConfirmationRequest?,
    ): ResponseEntity<ApiResponse<TogetherBuyConfirmationResponse>> {
        val response = togetherBuyConfirmationCommandService.request(groupBuyId, principal.id, request)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response))
    }

    @PutMapping("/{groupBuyId}/participation/confirmation")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 참여 최종 확약 또는 불참")
    fun decideTogetherBuyConfirmation(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @Valid @RequestBody request: TogetherBuyConfirmationDecisionRequest,
    ): ResponseEntity<ApiResponse<TogetherBuyParticipationResponse>> {
        val response = togetherBuyConfirmationDecisionCommandService.decide(groupBuyId, principal.id, request)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @GetMapping("/{groupBuyId}/dashboard")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 방 모집 현황 대시보드 조회")
    fun getTogetherBuyDashboard(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<TogetherBuyDashboardResponse>> {
        val response = togetherBuyDashboardQueryService.getDashboard(groupBuyId, principal.id)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @PutMapping("/{groupBuyId}/pickup")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 방 픽업 일시 변경")
    fun changeTogetherBuyPickupSchedule(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
        @Valid @RequestBody request: TogetherBuyPickupScheduleChangeRequest,
    ): ResponseEntity<ApiResponse<TogetherBuyPickupScheduleChangeResponse>> {
        val response = togetherBuyPickupScheduleCommandService.change(groupBuyId, principal.id, request)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @PostMapping("/{groupBuyId}/dissolution")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 방 해산")
    fun dissolveTogetherBuyRoom(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<TogetherBuyRoomDissolutionResponse>> {
        val response = togetherBuyRoomDissolutionCommandService.dissolve(groupBuyId, principal.id)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @GetMapping("/{groupBuyId}/waiting")
    @RequireCurrentRole(UserRole.BUYER)
    @Operation(summary = "함께 사기 참여 완료 대기 화면 조회")
    fun getTogetherBuyWaiting(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal,
    ): ResponseEntity<ApiResponse<TogetherBuyWaitingResponse>> =
        ResponseEntity.ok(ApiResponse.success(togetherBuyWaitingQueryService.getWaiting(groupBuyId, principal.id)))

    @GetMapping("/{groupBuyId}/entry-status")
    @Operation(summary = "함께 사기 링크 진입 상태 조회")
    fun getTogetherBuyRoomEntryStatus(
        @PathVariable groupBuyId: Long,
    ): ResponseEntity<ApiResponse<TogetherBuyRoomEntryResponse>> =
        ResponseEntity.ok(ApiResponse.success(togetherBuyRoomEntryQueryService.getEntryStatus(groupBuyId)))

    @GetMapping("/{groupBuyId}")
    @Operation(summary = "공구 상세 조회")
    @ApiResponses(
        value = [
            SwaggerApiResponse(responseCode = "200", description = "공구 상세 조회 성공"),
            SwaggerApiResponse(
                responseCode = "404",
                description = "공구를 찾을 수 없음",
                content = [Content(schema = Schema(implementation = ApiResponse::class))]
            )
        ]
    )
    fun getDetail(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal?
    ): ResponseEntity<ApiResponse<GroupBuyDetailResponse>> {
        log.info("[GroupBuyController] 공구 상세 조회 요청 수신: groupBuyId={}, userId={}", groupBuyId, principal?.id)

        val response = groupBuyService.getDetail(
            groupBuyId = groupBuyId,
            userId = principal?.id,
        )

        log.info("[GroupBuyController] 공구 상세 조회 응답 완료: groupBuyId={}", groupBuyId)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @GetMapping("/{groupBuyId}/share")
    @Operation(summary = "공유 메타데이터 조회")
    @ApiResponses(
        value = [
            SwaggerApiResponse(responseCode = "200", description = "공유 메타데이터 조회 성공"),
            SwaggerApiResponse(
                responseCode = "404",
                description = "공구를 찾을 수 없음",
                content = [Content(schema = Schema(implementation = ApiResponse::class))]
            )
        ]
    )
    fun getShareMeta(
        @PathVariable groupBuyId: Long
    ): ResponseEntity<ApiResponse<ShareMetaResponse>> {
        log.debug("[GroupBuyController] 공구 공유 메타데이터 조회 요청 수신: groupBuyId={}", groupBuyId)

        val response = groupBuyService.getShareMeta(groupBuyId)

        log.debug("[GroupBuyController] 공구 공유 메타데이터 조회 응답 완료: groupBuyId={}", groupBuyId)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @GetMapping("/{groupBuyId}/progress")
    @Operation(summary = "단일 공구 달성률 조회 (폴링용)")
    @ApiResponses(
        value = [
            SwaggerApiResponse(responseCode = "200", description = "단일 공구 달성률 조회 성공"),
            SwaggerApiResponse(
                responseCode = "404",
                description = "공구를 찾을 수 없음",
                content = [Content(schema = Schema(implementation = ApiResponse::class))]
            )
        ]
    )
    fun getProgress(
        @PathVariable groupBuyId: Long
    ): ResponseEntity<ApiResponse<GroupBuyProgressResponse>> {
        log.debug("[GroupBuyController] 공구 progress 단건 조회 요청 수신: groupBuyId={}", groupBuyId)

        val response = groupBuyService.getProgress(groupBuyId)

        log.debug("[GroupBuyController] 공구 progress 단건 조회 응답 완료: groupBuyId={}", groupBuyId)
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @GetMapping("/progress")
    @Operation(summary = "다건 공구 달성률 조회 (피드 갱신용)")
    @ApiResponses(
        value = [
            SwaggerApiResponse(responseCode = "200", description = "다건 공구 달성률 조회 성공"),
            SwaggerApiResponse(
                responseCode = "400",
                description = "잘못된 요청 (ids 누락/빈 목록/최대 20개 초과)",
                content = [Content(schema = Schema(implementation = ApiResponse::class))]
            )
        ]
    )
    fun getProgresses(
        @RequestParam ids: List<Long>
    ): ResponseEntity<ApiResponse<List<GroupBuyProgressItem>>> {
        validateProgressIds(ids)
        val distinctIds = ids.distinct()

        log.debug(
            "[GroupBuyController] 공구 progress 다건 조회 요청 수신: requestedSize={}, distinctSize={}",
            ids.size,
            distinctIds.size
        )

        val response = groupBuyService.getProgresses(distinctIds)

        log.debug(
            "[GroupBuyController] 공구 progress 다건 조회 응답 완료: requestedSize={}, returnedSize={}",
            distinctIds.size,
            response.size
        )
        return ResponseEntity.ok(ApiResponse.success(response))
    }

    @PostMapping("/{groupBuyId}/viewers/heartbeat")
    @Operation(summary = "공구 상세 조회자 heartbeat 조회/갱신")
    @ApiResponses(
        value = [
            SwaggerApiResponse(responseCode = "200", description = "조회자 heartbeat 조회/갱신 성공"),
            SwaggerApiResponse(
                responseCode = "404",
                description = "공구를 찾을 수 없음",
                content = [Content(schema = Schema(implementation = ApiResponse::class))]
            )
        ]
    )
    fun heartbeatViewer(
        @PathVariable groupBuyId: Long,
        @AuthenticationPrincipal principal: CustomUserPrincipal?,
        request: HttpServletRequest,
    ): ResponseEntity<ApiResponse<GroupBuyViewerCountResponse>> {
        val resolvedViewerSession = resolveViewerSessionId(principal?.id, request)
        log.info(
            "[GroupBuyController] 조회자 heartbeat 요청 수신: groupBuyId={}, userId={}, viewerSessionId={}",
            groupBuyId,
            principal?.id,
            resolvedViewerSession.viewerSessionId
        )

        val viewerResponse = groupBuyViewerService.heartbeat(
            groupBuyId = groupBuyId,
            userId = principal?.id,
            viewerSessionId = resolvedViewerSession.viewerSessionId
        )

        log.info(
            "[GroupBuyController] 조회자 heartbeat 응답 완료: groupBuyId={}, activeViewerCount={}",
            groupBuyId,
            viewerResponse.activeViewerCount
        )
        val responseEntity = ResponseEntity.ok()
        resolvedViewerSession.cookie?.let { responseEntity.header("Set-Cookie", it.toString()) }
        return responseEntity.body(ApiResponse.success(viewerResponse))
    }

    private fun resolveViewerSessionId(
        userId: Long?,
        request: HttpServletRequest,
    ): ResolvedViewerSession {
        val cookieValue = request.cookies
            ?.firstOrNull { it.name == VIEWER_SESSION_COOKIE_NAME }
            ?.value
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        if (cookieValue != null) {
            return ResolvedViewerSession(
                viewerSessionId = cookieValue,
                cookie = null,
            )
        }

        if (userId != null) {
            return ResolvedViewerSession(
                viewerSessionId = LOGGED_IN_VIEWER_SESSION_PLACEHOLDER,
                cookie = null,
            )
        }

        val newSessionId = UUID.randomUUID().toString()
        val cookie = ResponseCookie.from(VIEWER_SESSION_COOKIE_NAME, newSessionId)
            .path("/")
            .maxAge(VIEWER_SESSION_MAX_AGE_SECONDS)
            .sameSite("Lax")
            .httpOnly(true)
            .secure(request.isSecure)
            .build()

        return ResolvedViewerSession(
            viewerSessionId = newSessionId,
            cookie = cookie,
        )
    }

    private fun validateProgressIds(ids: List<Long>) {
        if (ids.isEmpty() || ids.size > MAX_PROGRESS_IDS || ids.any { it <= 0L }) {
            throw CustomException(ErrorCode.INVALID_INPUT)
        }
    }

    companion object {
        private const val MAX_PROGRESS_IDS = 20
        private const val VIEWER_SESSION_COOKIE_NAME = "viewerSessionId"
        private const val VIEWER_SESSION_MAX_AGE_SECONDS = 60L * 60L * 24L * 30L
        private const val LOGGED_IN_VIEWER_SESSION_PLACEHOLDER = "user-session-not-used"
    }

    private data class ResolvedViewerSession(
        val viewerSessionId: String,
        val cookie: ResponseCookie?,
    )
}
