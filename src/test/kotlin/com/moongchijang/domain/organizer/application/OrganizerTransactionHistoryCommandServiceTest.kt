package com.moongchijang.domain.organizer.application

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionHistory
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome
import com.moongchijang.domain.organizer.domain.repository.OrganizerTransactionHistoryRepository
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.time.LocalDateTime

class OrganizerTransactionHistoryCommandServiceTest {
    private val repository = mock(OrganizerTransactionHistoryRepository::class.java)
    private val service = OrganizerTransactionHistoryCommandService(repository)

    @Test
    fun `총대 방 완료 이력을 방당 한 번 저장한다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        val groupBuy = mock(GroupBuy::class.java)
        `when`(groupBuy.id).thenReturn(10L)
        `when`(groupBuy.organizer).thenReturn(organizer)
        `when`(repository.existsByGroupBuy_Id(10L)).thenReturn(false)

        service.record(groupBuy, OrganizerTransactionOutcome.COMPLETED, LocalDateTime.of(2026, 12, 8, 12, 0))

        val captor = ArgumentCaptor.forClass(OrganizerTransactionHistory::class.java)
        verify(repository).save(captor.capture())
        assertThat(captor.value.outcome).isEqualTo(OrganizerTransactionOutcome.COMPLETED)
        assertThat(captor.value.organizer).isSameAs(organizer)
    }
}
