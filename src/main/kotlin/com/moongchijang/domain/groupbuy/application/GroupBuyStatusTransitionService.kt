package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.notification.application.NotificationEventPublisher
import com.moongchijang.domain.notification.application.discord.AdminDiscordAlertService
import com.moongchijang.domain.participation.domain.entity.ParticipationStatus
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.application.OrganizerProfileCommandService
import com.moongchijang.domain.organizer.application.OrganizerTransactionHistoryCommandService
import com.moongchijang.domain.organizer.domain.entity.OrganizerTransactionOutcome
import com.moongchijang.domain.store.domain.repository.StoreStaffRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import com.moongchijang.global.time.kstNow
import com.moongchijang.global.time.TimePolicy
import java.time.Clock
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime

@Service
class GroupBuyStatusTransitionService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val storeStaffRepository: StoreStaffRepository,
    private val notificationEventPublisher: NotificationEventPublisher,
    private val adminDiscordAlertService: AdminDiscordAlertService,
    private val organizerProfileCommandService: OrganizerProfileCommandService,
    private val organizerTransactionHistoryCommandService: OrganizerTransactionHistoryCommandService,
    private val transactionManager: PlatformTransactionManager,
    private val clock: Clock,
    @Value("\${groupbuy.status-transition.batch-size:500}")
    private val batchSize: Int
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun transitionExpiredGroupBuys() {
        transitionExpiredGroupBuysAt(clock.kstNow())
    }

    fun transitionExpiredGroupBuysAt(now: LocalDateTime) {
        val effectiveBatchSize = batchSize.coerceAtLeast(1)
        val pageable = PageRequest.of(0, effectiveBatchSize, Sort.by(Sort.Order.asc("deadline"), Sort.Order.asc("id")))
        var total = 0
        var inProgressToFailed = 0
        var achievedToCompleted = 0
        var batchCount = 0

        while (true) {
            val result = requiresNewTransactionTemplate().execute {
                transitionOneBatch(now, pageable)
            } ?: BatchTransitionResult.EMPTY

            if (result.total == 0) {
                break
            }

            batchCount++
            total += result.total
            inProgressToFailed += result.inProgressToFailed
            achievedToCompleted += result.achievedToCompleted

            if (result.total < effectiveBatchSize) {
                break
            }
        }

        log.info(
            "[GroupBuyStatusTransitionService] deadline 자동 전이 완료: total={}, inProgressToFailed={}, achievedToCompleted={}, batchSize={}, batchCount={}",
            total, inProgressToFailed, achievedToCompleted, effectiveBatchSize, batchCount
        )
    }

    private fun transitionOneBatch(now: LocalDateTime, pageable: PageRequest): BatchTransitionResult {
        val targets = groupBuyRepository.findByStatusInAndDeadlineLessThanEqual(
            statuses = listOf(GroupBuyStatus.IN_PROGRESS, GroupBuyStatus.ACHIEVED),
            deadline = now,
            pageable = pageable
        )
        if (targets.isEmpty()) {
            return BatchTransitionResult.EMPTY
        }

        val ownerUserIdsByStoreId = storeStaffRepository.findStoreStaffMappingsByStoreIdIn(
            targets.map { it.store.id }.distinct()
        ).groupBy(
            keySelector = { it.storeId },
            valueTransform = { it.userId }
        )

        var inProgressToFailed = 0
        var achievedToCompleted = 0

        targets.forEach { groupBuy ->
            when (groupBuy.status) {
                GroupBuyStatus.IN_PROGRESS -> {
                    groupBuy.transitionToFailedByDeadline(now)
                    organizerTransactionHistoryCommandService.record(
                        groupBuy,
                        OrganizerTransactionOutcome.UNFULFILLED,
                        now.toStorageTime(),
                    )
                    closeParticipationsAfterRecruitmentDeadline(groupBuy.id, now)
                    val participantUserIds = participationRepository.findDistinctUserIdsByGroupBuyId(groupBuy.id)
                    publishApplyGroupBuyFailedEvent(groupBuy.id, participantUserIds, now)
                    publishOwnerGroupBuyFailedEvent(
                        groupBuyId = groupBuy.id,
                        ownerUserIds = ownerUserIdsByStoreId[groupBuy.store.id].orEmpty().distinct(),
                        occurredAt = now
                    )
                    adminDiscordAlertService.sendGroupBuyFailed(groupBuy, participantUserIds.size)
                    inProgressToFailed++
                }
                GroupBuyStatus.ACHIEVED -> {
                    groupBuy.transitionToCompletedByDeadline(now)
                    groupBuy.organizer?.id?.let { organizerProfileCommandService.recordCompletedRoom(it, now) }
                    organizerTransactionHistoryCommandService.record(
                        groupBuy,
                        OrganizerTransactionOutcome.COMPLETED,
                        now.toStorageTime(),
                    )
                    achievedToCompleted++
                }
                else -> Unit
            }
        }
        groupBuyRepository.flush()
        return BatchTransitionResult(
            total = targets.size,
            inProgressToFailed = inProgressToFailed,
            achievedToCompleted = achievedToCompleted
        )
    }

    private fun requiresNewTransactionTemplate(): TransactionTemplate =
        TransactionTemplate(transactionManager).apply {
            propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
        }

    private fun LocalDateTime.toStorageTime(): LocalDateTime =
        atZone(TimePolicy.BUSINESS_ZONE_ID)
            .withZoneSameInstant(TimePolicy.STORAGE_ZONE_ID)
            .toLocalDateTime()

    private fun publishApplyGroupBuyFailedEvent(groupBuyId: Long, participantUserIds: List<Long>, occurredAt: LocalDateTime) {
        if (participantUserIds.isEmpty()) return

        notificationEventPublisher.publishApplyGroupBuyFailed(
            groupBuyId = groupBuyId,
            participantUserIds = participantUserIds,
            occurredAt = occurredAt
        )
    }

    private fun publishOwnerGroupBuyFailedEvent(groupBuyId: Long, ownerUserIds: List<Long>, occurredAt: LocalDateTime) {
        if (ownerUserIds.isEmpty()) return

        notificationEventPublisher.publishOwnerGroupBuyFailed(
            groupBuyId = groupBuyId,
            ownerUserIds = ownerUserIds,
            occurredAt = occurredAt
        )
    }

    private fun closeParticipationsAfterRecruitmentDeadline(groupBuyId: Long, cancelledAt: LocalDateTime) {
        // V2 함께 사기는 결제 전 모집 마감이므로 참여 내역을 취소 처리하며 환불 대상을 만들지 않는다.
        participationRepository.updateStatusByGroupBuyIdAndStatus(
            groupBuyId = groupBuyId,
            oldStatus = ParticipationStatus.PENDING,
            newStatus = ParticipationStatus.CANCELLED,
            cancelledAt = cancelledAt
        )
        // 기존 선결제 공구 데이터는 종전 환불 대기 전이 규칙을 유지한다.
        participationRepository.updateStatusByGroupBuyIdAndStatus(
            groupBuyId = groupBuyId,
            oldStatus = ParticipationStatus.PAID_WAITING_GOAL,
            newStatus = ParticipationStatus.REFUND_PENDING,
            cancelledAt = cancelledAt
        )
    }

    private data class BatchTransitionResult(
        val total: Int,
        val inProgressToFailed: Int,
        val achievedToCompleted: Int
    ) {
        companion object {
            val EMPTY = BatchTransitionResult(0, 0, 0)
        }
    }
}
