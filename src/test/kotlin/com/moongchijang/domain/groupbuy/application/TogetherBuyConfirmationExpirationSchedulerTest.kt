package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.infrastructure.lock.RedisLockUtil
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension

@ExtendWith(MockitoExtension::class)
class TogetherBuyConfirmationExpirationSchedulerTest {
    @Mock
    private lateinit var expirationService: TogetherBuyConfirmationExpirationService

    @Mock
    private lateinit var redisLockUtil: RedisLockUtil

    @Test
    fun `스케줄러는 분산락을 획득하면 만료 확약 처리 서비스를 호출한다`() {
        val scheduler = scheduler()
        `when`(redisLockUtil.tryLockOrThrow("groupBuy:confirmation-expiration", 100L, 55_000L)).thenReturn("token")
        `when`(redisLockUtil.unlock("groupBuy:confirmation-expiration", "token")).thenReturn(true)

        scheduler.expirePendingConfirmations()

        verify(expirationService).expirePendingConfirmations()
        verify(redisLockUtil).unlock("groupBuy:confirmation-expiration", "token")
    }

    @Test
    fun `다른 인스턴스가 분산락을 보유하면 실행을 건너뛴다`() {
        val scheduler = scheduler()
        `when`(redisLockUtil.tryLockOrThrow("groupBuy:confirmation-expiration", 100L, 55_000L))
            .thenThrow(CustomException(ErrorCode.GROUPBUY_LOCK_ACQUISITION_FAILED))

        assertDoesNotThrow { scheduler.expirePendingConfirmations() }

        verify(expirationService, never()).expirePendingConfirmations()
    }

    private fun scheduler() = TogetherBuyConfirmationExpirationScheduler(
        togetherBuyConfirmationExpirationService = expirationService,
        redisLockUtil = redisLockUtil,
        lockWaitMs = 100L,
        lockLeaseMs = 55_000L,
    )
}
