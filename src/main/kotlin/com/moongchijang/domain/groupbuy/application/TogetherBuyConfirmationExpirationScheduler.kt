package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.infrastructure.lock.RedisLockUtil
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.util.concurrent.atomic.AtomicBoolean

@Component
class TogetherBuyConfirmationExpirationScheduler(
    private val togetherBuyConfirmationExpirationService: TogetherBuyConfirmationExpirationService,
    private val redisLockUtil: RedisLockUtil,
    @Value("\${groupbuy.confirmation-expiration.lock.wait-ms:100}")
    private val lockWaitMs: Long,
    @Value("\${groupbuy.confirmation-expiration.lock.lease-ms:55000}")
    private val lockLeaseMs: Long,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val running = AtomicBoolean(false)

    @Scheduled(fixedDelayString = "\${groupbuy.confirmation-expiration.fixed-delay-ms:60000}")
    fun expirePendingConfirmations() {
        if (!running.compareAndSet(false, true)) {
            log.warn("[TogetherBuyConfirmationExpirationScheduler] 이전 실행이 아직 진행 중이어서 이번 실행을 건너뜁니다.")
            return
        }

        try {
            val token = try {
                redisLockUtil.tryLockOrThrow(LOCK_KEY, waitMs = lockWaitMs, leaseMs = lockLeaseMs)
            } catch (e: CustomException) {
                if (e.errorCode == ErrorCode.GROUPBUY_LOCK_ACQUISITION_FAILED) {
                    log.warn("[TogetherBuyConfirmationExpirationScheduler] 다른 인스턴스에서 실행 중이어서 이번 실행을 건너뜁니다.")
                    return
                }
                throw e
            }
            try {
                togetherBuyConfirmationExpirationService.expirePendingConfirmations()
            } finally {
                if (!redisLockUtil.unlock(LOCK_KEY, token)) {
                    log.warn("[TogetherBuyConfirmationExpirationScheduler] 분산락 해제 실패: key={}", LOCK_KEY)
                }
            }
        } finally {
            running.set(false)
        }
    }

    private companion object {
        const val LOCK_KEY = "groupBuy:confirmation-expiration"
    }
}
