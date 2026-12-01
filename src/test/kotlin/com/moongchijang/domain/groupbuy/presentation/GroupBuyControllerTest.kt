package com.moongchijang.domain.groupbuy.presentation

import com.moongchijang.domain.groupbuy.application.GroupBuyService
import com.moongchijang.domain.groupbuy.application.GroupBuyViewerService
import com.moongchijang.domain.groupbuy.application.TogetherBuyParticipationCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyParticipantRosterQueryService
import com.moongchijang.domain.groupbuy.application.TogetherBuyConfirmationCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyConfirmationDecisionCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyDashboardQueryService
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationRequestStatus
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationDecisionRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyConfirmationStatus
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipantRole
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyParticipationStatus
import com.moongchijang.domain.groupbuy.application.TogetherBuyRoomCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyPickupScheduleCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyRoomDissolutionCommandService
import com.moongchijang.domain.groupbuy.application.TogetherBuyWaitingQueryService
import com.moongchijang.domain.groupbuy.application.TogetherBuyRoomEntryQueryService
import com.moongchijang.domain.groupbuy.application.dto.GroupBuyViewerCountResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomAlternativeAction
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomEntryResponse
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomEntryStatus
import com.moongchijang.domain.user.domain.entity.UserRole
import com.moongchijang.security.principal.CustomUserPrincipal
import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.mock.web.MockHttpServletRequest

class GroupBuyControllerTest {

    private val groupBuyService: GroupBuyService = Mockito.mock(GroupBuyService::class.java)
    private val groupBuyViewerService: GroupBuyViewerService = Mockito.mock(GroupBuyViewerService::class.java)
    private val togetherBuyRoomCommandService: TogetherBuyRoomCommandService = Mockito.mock(TogetherBuyRoomCommandService::class.java)
    private val togetherBuyParticipationCommandService: TogetherBuyParticipationCommandService = Mockito.mock(TogetherBuyParticipationCommandService::class.java)
    private val togetherBuyParticipantRosterQueryService: TogetherBuyParticipantRosterQueryService = Mockito.mock(TogetherBuyParticipantRosterQueryService::class.java)
    private val togetherBuyConfirmationCommandService: TogetherBuyConfirmationCommandService = Mockito.mock(TogetherBuyConfirmationCommandService::class.java)
    private val togetherBuyConfirmationDecisionCommandService: TogetherBuyConfirmationDecisionCommandService = Mockito.mock(TogetherBuyConfirmationDecisionCommandService::class.java)
    private val togetherBuyDashboardQueryService: TogetherBuyDashboardQueryService = Mockito.mock(TogetherBuyDashboardQueryService::class.java)
    private val togetherBuyPickupScheduleCommandService: TogetherBuyPickupScheduleCommandService = Mockito.mock(TogetherBuyPickupScheduleCommandService::class.java)
    private val togetherBuyRoomDissolutionCommandService: TogetherBuyRoomDissolutionCommandService = Mockito.mock(TogetherBuyRoomDissolutionCommandService::class.java)
    private val togetherBuyWaitingQueryService: TogetherBuyWaitingQueryService = Mockito.mock(TogetherBuyWaitingQueryService::class.java)
    private val togetherBuyRoomEntryQueryService: TogetherBuyRoomEntryQueryService = Mockito.mock(TogetherBuyRoomEntryQueryService::class.java)
    private val controller = GroupBuyController(
        groupBuyService,
        groupBuyViewerService,
        togetherBuyRoomCommandService,
        togetherBuyParticipationCommandService,
        togetherBuyParticipantRosterQueryService,
        togetherBuyConfirmationCommandService,
        togetherBuyConfirmationDecisionCommandService,
        togetherBuyDashboardQueryService,
        togetherBuyPickupScheduleCommandService,
        togetherBuyRoomDissolutionCommandService,
        togetherBuyWaitingQueryService,
        togetherBuyRoomEntryQueryService,
    )

    @Test
    fun `비로그인 조회자 heartbeat 요청 시 쿠키가 없으면 viewerSessionId를 발급한다`() {
        Mockito.`when`(groupBuyViewerService.heartbeat(Mockito.eq(101L), Mockito.isNull(), Mockito.anyString()))
            .thenReturn(GroupBuyViewerCountResponse(1, false, 10))
        val request = MockHttpServletRequest()

        val result = controller.heartbeatViewer(
            groupBuyId = 101L,
            principal = null,
            request = request,
        )

        val setCookie = result.headers.getFirst("Set-Cookie")
        assertNotNull(setCookie)
        val cookieHeader = setCookie!!
        assertTrue(cookieHeader.contains("viewerSessionId="))
        assertTrue(cookieHeader.contains("Max-Age=2592000"))
        assertTrue(cookieHeader.contains("HttpOnly"))
        assertTrue(cookieHeader.contains("SameSite=Lax"))
    }

    @Test
    fun `비로그인 조회자 heartbeat 요청 시 기존 쿠키를 재사용한다`() {
        Mockito.`when`(groupBuyViewerService.heartbeat(102L, null, "session-fixed-123"))
            .thenReturn(GroupBuyViewerCountResponse(2, false, 10))
        val request = MockHttpServletRequest()
        request.setCookies(Cookie("viewerSessionId", "session-fixed-123"))

        val result = controller.heartbeatViewer(
            groupBuyId = 102L,
            principal = null,
            request = request,
        )

        assertEquals(null, result.headers.getFirst("Set-Cookie"))
        Mockito.verify(groupBuyViewerService)
            .heartbeat(102L, null, "session-fixed-123")
    }

    @Test
    fun `로그인 조회자 heartbeat 요청 시 userId를 우선 사용한다`() {
        Mockito.`when`(groupBuyViewerService.heartbeat(103L, 77L, "session-login-123"))
            .thenReturn(GroupBuyViewerCountResponse(3, false, 10))
        val request = MockHttpServletRequest()
        request.setCookies(Cookie("viewerSessionId", "session-login-123"))
        val principal = CustomUserPrincipal(
            id = 77L,
            email = "viewer@example.com",
            role = UserRole.BUYER,
        )
        val result = controller.heartbeatViewer(
            groupBuyId = 103L,
            principal = principal,
            request = request,
        )

        Mockito.verify(groupBuyViewerService).heartbeat(103L, 77L, "session-login-123")
        assertEquals(null, result.headers.getFirst("Set-Cookie"))
    }

    @Test
    fun `로그인 조회자 heartbeat 요청 시 쿠키가 없어도 placeholder 세션으로 처리한다`() {
        Mockito.`when`(groupBuyViewerService.heartbeat(104L, 88L, "user-session-not-used"))
            .thenReturn(GroupBuyViewerCountResponse(4, false, 10))
        val request = MockHttpServletRequest()
        val principal = CustomUserPrincipal(
            id = 88L,
            email = "viewer2@example.com",
            role = UserRole.BUYER,
        )

        val result = controller.heartbeatViewer(
            groupBuyId = 104L,
            principal = principal,
            request = request,
        )

        Mockito.verify(groupBuyViewerService).heartbeat(104L, 88L, "user-session-not-used")
        assertEquals(null, result.headers.getFirst("Set-Cookie"))
    }

    @Test
    fun `총대가 최종 확약을 요청하면 201을 반환한다`() {
        val principal = CustomUserPrincipal(id = 77L, email = "organizer@example.com", role = UserRole.BUYER)
        val request = TogetherBuyConfirmationRequest()
        val response = TogetherBuyConfirmationResponse(
            groupBuyId = 105L,
            status = TogetherBuyConfirmationRequestStatus.REQUESTED,
            confirmationDeadline = java.time.LocalDateTime.of(2026, 6, 1, 11, 0),
            confirmedParticipantCount = 0,
            pendingParticipantCount = 2,
        )
        Mockito.`when`(togetherBuyConfirmationCommandService.request(105L, 77L, request)).thenReturn(response)

        val result = controller.requestTogetherBuyConfirmation(105L, principal, request)

        assertEquals(201, result.statusCode.value())
        assertEquals(response, result.body?.data)
    }

    @Test
    fun `참여자가 최종 확약하면 200을 반환한다`() {
        val principal = CustomUserPrincipal(id = 78L, email = "participant@example.com", role = UserRole.BUYER)
        val request = TogetherBuyConfirmationDecisionRequest(confirmed = true)
        val response = TogetherBuyParticipationResponse(
            participationId = 3L,
            userId = 78L,
            nickname = "참여자",
            role = TogetherBuyParticipantRole.PARTICIPANT,
            status = TogetherBuyParticipationStatus.JOINED,
            quantity = 2,
            productAmount = 12_000,
            confirmationStatus = TogetherBuyConfirmationStatus.CONFIRMED,
            quantityAdjusted = false,
        )
        Mockito.`when`(togetherBuyConfirmationDecisionCommandService.decide(105L, 78L, request)).thenReturn(response)

        val result = controller.decideTogetherBuyConfirmation(105L, principal, request)

        assertEquals(200, result.statusCode.value())
        assertEquals(response, result.body?.data)
    }

    @Test
    fun `비로그인 사용자도 종료 방 링크 진입 상태를 조회한다`() {
        val response = TogetherBuyRoomEntryResponse(
            groupBuyId = 106L,
            entryStatus = TogetherBuyRoomEntryStatus.EXPIRED,
            alternativeActions = listOf(
                TogetherBuyRoomAlternativeAction.CREATE_TOGETHER_BUY,
                TogetherBuyRoomAlternativeAction.BUY_ALONE,
            ),
        )
        Mockito.`when`(togetherBuyRoomEntryQueryService.getEntryStatus(106L)).thenReturn(response)

        val result = controller.getTogetherBuyRoomEntryStatus(106L)

        assertEquals(200, result.statusCode.value())
        assertEquals(response, result.body?.data)
    }
}
