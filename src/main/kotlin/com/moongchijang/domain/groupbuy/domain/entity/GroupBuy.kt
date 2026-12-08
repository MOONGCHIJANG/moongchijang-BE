package com.moongchijang.domain.groupbuy.domain.entity

import com.moongchijang.domain.product.domain.entity.Product
import com.moongchijang.domain.store.domain.entity.Store
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.global.entity.BaseEntity
import com.moongchijang.global.time.TimePolicy
import jakarta.persistence.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Entity
@Table(
    name = "group_buys",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_group_buys_organizer_creation_idempotency_key",
            columnNames = ["organizer_user_id", "creation_idempotency_key"],
        ),
    ],
)
class GroupBuy(

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    var store: Store,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    var product: Product? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organizer_user_id")
    var organizer: User? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_buy_request_id")
    var groupBuyRequest: GroupBuyRequest? = null,

    @Column(length = 500)
    var thumbnailKey: String? = null,

    @Column(nullable = false, length = 100)
    var productName: String,

    @Column(nullable = false, columnDefinition = "TEXT")
    var productDescription: String,

    @Column(nullable = false)
    var price: Int,

    @Column(name = "original_price")
    var originalPrice: Int? = null,

    @Column(nullable = false)
    var targetQuantity: Int,

    @Column(name = "min_quantity")
    var minQuantity: Int? = null,

    @Column(nullable = false)
    var currentQuantity: Int = 0,

    @Column(nullable = false)
    var maxQuantity: Int,

    @Column(name = "is_solo_room", nullable = false)
    var isSoloRoom: Boolean = false,

    @Column(name = "resale_prohibition_agreed", nullable = false)
    var resaleProhibitionAgreed: Boolean = false,

    @Column(name = "per_user_limit")
    var perUserLimit: Int? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: GroupBuyStatus,

    @Column(name = "recruitment_start_at", nullable = false)
    var recruitmentStartAt: LocalDateTime,

    @Column(nullable = false)
    var deadline: LocalDateTime,

    @Column(name = "payment_deadline")
    var paymentDeadline: LocalDateTime? = null,

    @Column(name = "locked_at")
    var lockedAt: LocalDateTime? = null,

    @Column(name = "confirmation_deadline")
    var confirmationDeadline: LocalDateTime? = null,

    @Column(name = "paid_at")
    var paidAt: LocalDateTime? = null,

    @Column(nullable = false)
    var pickupDate: LocalDate,

    @Column(nullable = false)
    var pickupTimeStart: LocalTime,

    @Column(nullable = false)
    var pickupTimeEnd: LocalTime,

    @Column(nullable = false, length = 200)
    var pickupLocation: String,

    @Column(name = "pickup_contact", length = 20)
    var pickupContact: String? = null,

    @Column(name = "store_closed_pickup_change", nullable = false)
    var storeClosedPickupChange: Boolean = false,

    @Column(name = "creation_idempotency_key", length = 100)
    var creationIdempotencyKey: String? = null,

    @Column(nullable = false)
    var shareCount: Int = 0,

    @Enumerated(EnumType.STRING)
    @Column(name = "close_reason", length = 30)
    var closeReason: GroupBuyCloseReason? = null,

    @Column(name = "close_reason_detail", length = 100)
    var closeReasonDetail: String? = null,

    @Column(name = "close_requested_at")
    var closeRequestedAt: LocalDateTime? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "close_request_review_status", length = 20)
    var closeRequestReviewStatus: GroupBuyCloseRequestReviewStatus? = null,

    @Column(name = "close_request_rejection_reason", length = 200)
    var closeRequestRejectionReason: String? = null,

    @Column(name = "close_reviewed_at")
    var closeReviewedAt: LocalDateTime? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "closed_by_type", length = 20)
    var closedByType: GroupBuyClosedByType? = null,

    @Column(name = "achieved_at")
    var achievedAt: LocalDateTime? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 30)
    var orderStatus: GroupBuyOrderStatus = GroupBuyOrderStatus.PENDING,

    @Column(name = "order_owner_contacted_at")
    var orderOwnerContactedAt: LocalDateTime? = null,

    @Column(name = "order_confirmed_at")
    var orderConfirmedAt: LocalDateTime? = null,

    @Column(name = "order_cancelled_at")
    var orderCancelledAt: LocalDateTime? = null,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0L

) : BaseEntity()
{
    fun adjustCurrentQuantityBy(delta: Int) {
        val adjustedQuantity = currentQuantity + delta
        require(adjustedQuantity in 0..maxQuantity) { "공구 현재 수량은 0 이상 최대 수량 이하여야 합니다." }
        currentQuantity = adjustedQuantity
    }

    fun requestParticipantConfirmation(deadline: LocalDateTime) {
        require(confirmationDeadline == null) { "이미 최종 확약을 요청한 방입니다." }
        confirmationDeadline = deadline
    }

    fun changePickupSchedule(
        pickupDate: LocalDate,
        pickupTimeStart: LocalTime,
        pickupTimeEnd: LocalTime,
        paymentDeadline: LocalDateTime,
    ) {
        requireStatus(GroupBuyStatus.IN_PROGRESS)
        require(confirmationDeadline == null) { "최종 확약이 시작된 방은 픽업 일시를 변경할 수 없습니다." }
        this.pickupDate = pickupDate
        this.pickupTimeStart = pickupTimeStart
        this.pickupTimeEnd = pickupTimeEnd
        this.deadline = paymentDeadline
        this.paymentDeadline = paymentDeadline
        this.storeClosedPickupChange = false
    }

    fun syncStoreClosedPickupChange(required: Boolean) {
        storeClosedPickupChange = required
    }

    fun isParticipantConfirmationRequested(): Boolean = confirmationDeadline != null

    fun transitionToAchieved(achievedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)) {
        requireStatus(GroupBuyStatus.IN_PROGRESS)
        status = GroupBuyStatus.ACHIEVED
        this.achievedAt = achievedAt
    }

    fun markOrderOwnerContacted(contactedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)) {
        requireStatus(GroupBuyStatus.ACHIEVED)
        orderOwnerContactedAt = contactedAt
    }

    fun confirmOrder(confirmedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)) {
        requireStatus(GroupBuyStatus.ACHIEVED)
        orderStatus = GroupBuyOrderStatus.CONFIRMED
        orderConfirmedAt = confirmedAt
        orderCancelledAt = null
    }

    fun cancelOrder(cancelledAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)) {
        requireStatus(GroupBuyStatus.ACHIEVED)
        orderStatus = GroupBuyOrderStatus.CANCELLED
        orderCancelledAt = cancelledAt
        orderConfirmedAt = null
    }

    fun transitionToCompletedByDeadline(now: LocalDateTime) {
        requireStatus(GroupBuyStatus.ACHIEVED)
        require(deadline <= now) { "deadline 이 지나지 않아 COMPLETED 로 전이할 수 없습니다." }
        status = GroupBuyStatus.COMPLETED
    }

    fun transitionToFailedByDeadline(now: LocalDateTime) {
        requireStatus(GroupBuyStatus.IN_PROGRESS)
        require(deadline <= now) { "deadline 이 지나지 않아 FAILED 로 전이할 수 없습니다." }
        status = GroupBuyStatus.FAILED
    }

    fun transitionToCompletedWhenMaxQuantityReached() {
        requireStatus(GroupBuyStatus.ACHIEVED)
        require(currentQuantity >= maxQuantity) { "max 수량 미달성 상태에서는 COMPLETED 로 전이할 수 없습니다." }
        status = GroupBuyStatus.COMPLETED
    }

    fun transitionToClosed() {
        if (status == GroupBuyStatus.CLOSED) {
            return
        }
        require(status == GroupBuyStatus.IN_PROGRESS || status == GroupBuyStatus.ACHIEVED) {
            "CLOSED 는 IN_PROGRESS 또는 ACHIEVED 상태에서만 전이할 수 있습니다."
        }
        status = GroupBuyStatus.CLOSED
    }

    fun closeByOwner(
        reason: GroupBuyCloseReason,
        reasonDetail: String?,
        requestedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)
    ) {
        closeReason = reason
        closeReasonDetail = reasonDetail
        closeRequestedAt = requestedAt
        closeRequestReviewStatus = GroupBuyCloseRequestReviewStatus.APPROVED
        closeRequestRejectionReason = null
        closeReviewedAt = requestedAt
        closedByType = GroupBuyClosedByType.OWNER
        transitionToClosed()
    }

    fun requestCloseReview(
        reason: GroupBuyCloseReason,
        reasonDetail: String?,
        requestedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)
    ) {
        require(status == GroupBuyStatus.IN_PROGRESS || status == GroupBuyStatus.ACHIEVED) {
            "IN_PROGRESS 또는 ACHIEVED 상태에서만 마감 요청을 할 수 있습니다."
        }
        require(reason == GroupBuyCloseReason.OTHER) {
            "기타(OTHER) 사유만 검토 요청을 할 수 있습니다."
        }
        require(closeRequestReviewStatus != GroupBuyCloseRequestReviewStatus.PENDING) {
            "이미 검토 대기 중인 마감 요청이 존재합니다."
        }
        closeReason = reason
        closeReasonDetail = reasonDetail
        closeRequestedAt = requestedAt
        closeRequestReviewStatus = GroupBuyCloseRequestReviewStatus.PENDING
        closeRequestRejectionReason = null
        closeReviewedAt = null
        closedByType = null
    }

    fun approveCloseReview(reviewedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)) {
        require(closeRequestReviewStatus == GroupBuyCloseRequestReviewStatus.PENDING) {
            "PENDING 상태의 마감 요청만 승인할 수 있습니다."
        }
        closeRequestReviewStatus = GroupBuyCloseRequestReviewStatus.APPROVED
        closeRequestRejectionReason = null
        closeReviewedAt = reviewedAt
        closedByType = GroupBuyClosedByType.OWNER
        transitionToClosed()
    }

    fun rejectCloseReview(
        rejectionReason: String,
        reviewedAt: LocalDateTime = LocalDateTime.now(TimePolicy.STORAGE_ZONE_ID)
    ) {
        require(closeRequestReviewStatus == GroupBuyCloseRequestReviewStatus.PENDING) {
            "PENDING 상태의 마감 요청만 반려할 수 있습니다."
        }
        closeRequestReviewStatus = GroupBuyCloseRequestReviewStatus.REJECTED
        closeRequestRejectionReason = rejectionReason
        closeReviewedAt = reviewedAt
        closedByType = null
    }

    fun isTerminalStatus(): Boolean {
        return status == GroupBuyStatus.COMPLETED || status == GroupBuyStatus.FAILED || status == GroupBuyStatus.CLOSED
    }

    private fun requireStatus(expected: GroupBuyStatus) {
        require(status == expected) { "${expected.name} 전이 조건을 만족하지 않습니다. 현재 상태: ${status.name}" }
    }
}
