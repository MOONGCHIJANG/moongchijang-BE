package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Optional

class TogetherBuyRoomDissolutionCommandServiceTest {
    private val repository = mock(GroupBuyRepository::class.java)
    private val now = LocalDateTime.of(2026, 12, 1, 10, 0)
    private val service = TogetherBuyRoomDissolutionCommandService(
        repository,
        Clock.fixed(now.atZone(ZoneId.of("Asia/Seoul")).toInstant(), ZoneId.of("Asia/Seoul")),
    )

    @Test
    fun `총대는 모집 중인 방을 해산할 수 있다`() {
        val room = room()
        `when`(repository.findWithLockById(room.id)).thenReturn(Optional.of(room))

        val response = service.dissolve(room.id, 1L)

        assertThat(response.status).isEqualTo(GroupBuyStatus.CLOSED)
        assertThat(response.dissolvedAt).isEqualTo(now)
        assertThat(room.closeRequestedAt).isEqualTo(now)
    }

    @Test
    fun `총대가 아닌 사용자는 방을 해산할 수 없다`() {
        val room = room()
        `when`(repository.findWithLockById(room.id)).thenReturn(Optional.of(room))

        val exception = assertThrows<CustomException> { service.dissolve(room.id, 2L) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.FORBIDDEN)
    }

    private fun room() = GroupBuyFixture.createGroupBuy(
        id = 10L,
        status = GroupBuyStatus.IN_PROGRESS,
        deadline = now.plusDays(1),
    ).apply {
        organizer = UserFixture.createKakaoUser(id = 1L)
    }
}
