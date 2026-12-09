package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomCreateRequest
import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomCreatedResponse
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicy
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicyService
import com.moongchijang.domain.organizer.application.OrganizerRegistrationService
import com.moongchijang.domain.organizer.application.OrganizerRiskHoldService
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.domain.product.domain.entity.Product
import com.moongchijang.domain.product.domain.entity.ProductStatus
import com.moongchijang.domain.product.domain.repository.ProductRepository
import com.moongchijang.domain.store.application.StorePickupPolicyService
import com.moongchijang.domain.store.domain.entity.StoreSalesStatus
import com.moongchijang.domain.user.domain.repository.UserRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.global.time.kstNow
import com.moongchijang.global.time.utcNow
import org.slf4j.MDC
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

@Service
@Transactional
class TogetherBuyRoomCommandService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val productRepository: ProductRepository,
    private val userRepository: UserRepository,
    private val organizerRegistrationService: OrganizerRegistrationService,
    private val organizerOpeningPolicyService: OrganizerOpeningPolicyService,
    private val organizerRiskHoldService: OrganizerRiskHoldService,
    private val storePickupPolicyService: StorePickupPolicyService,
    private val roomTransitionAuditService: RoomTransitionAuditService,
    private val clock: Clock,
) {

    fun create(userId: Long, request: TogetherBuyRoomCreateRequest, idempotencyKey: String? = null): TogetherBuyRoomCreatedResponse {
        if (!request.resaleProhibitionAgreed) {
            throw CustomException(ErrorCode.INVALID_INPUT)
        }
        val normalizedIdempotencyKey = idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedIdempotencyKey != null && normalizedIdempotencyKey.length > 100) {
            throw CustomException(ErrorCode.INVALID_INPUT)
        }
        if (normalizedIdempotencyKey != null) {
            groupBuyRepository.findByOrganizer_IdAndCreationIdempotencyKey(userId, normalizedIdempotencyKey)?.let {
                return TogetherBuyRoomCreatedResponse.from(it, it.createdAt ?: clock.kstNow())
            }
        }
        val organizerForRiskCheck = userRepository.findByIdAndDeletedAtIsNull(userId)
            ?: userRepository.findWithLockByIdAndDeletedAtIsNull(userId)
            ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
        organizerRiskHoldService.validateRoomOpening(organizerForRiskCheck, clock.utcNow())
        val organizer = userRepository.findWithLockByIdAndDeletedAtIsNull(userId)
            ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
        val product = productRepository.findWithStoreById(request.storeProductId)
            ?: throw CustomException(ErrorCode.PRODUCT_NOT_FOUND)
        val registrationStatus = organizerRegistrationService.getStatus(userId)
        if (!registrationStatus.canOpenTogetherRoom) {
            throw CustomException(ErrorCode.GROUPBUY_ORGANIZER_REGISTRATION_INCOMPLETE)
        }
        val openingPolicy = organizerOpeningPolicyService.getPolicy(userId)
        if (openingPolicy.activeRoomCount >= openingPolicy.maxConcurrentRooms) {
            throw CustomException(
                ErrorCode.GROUPBUY_ORGANIZER_ACTIVE_ROOM_LIMIT_EXCEEDED,
                "동시 진행 방은 최대 ${openingPolicy.maxConcurrentRooms}개까지 개설할 수 있습니다.",
            )
        }
        val roomMaxQuantity = resolveRoomMaxQuantity(product, openingPolicy)

        validateProductAndQuantity(product, request, roomMaxQuantity)
        val paymentDeadline = findPaymentDeadline(product, request)
        val now = clock.kstNow()
        val room = groupBuyRepository.save(
            GroupBuy(
                store = product.store,
                product = product,
                organizer = organizer,
                thumbnailKey = product.thumbnailKey,
                productName = product.name,
                productDescription = product.description,
                price = product.unitPrice,
                targetQuantity = product.minQuantity,
                minQuantity = product.minQuantity,
                currentQuantity = request.organizerQuantity,
                maxQuantity = roomMaxQuantity,
                isSoloRoom = request.isSoloRoom,
                resaleProhibitionAgreed = request.resaleProhibitionAgreed,
                status = GroupBuyStatus.IN_PROGRESS,
                recruitmentStartAt = now,
                deadline = paymentDeadline,
                paymentDeadline = paymentDeadline,
                pickupDate = request.pickupDate,
                pickupTimeStart = request.pickupSlotStart,
                pickupTimeEnd = request.pickupSlotEnd,
                pickupLocation = product.store.address,
                pickupContact = product.store.phoneNumber,
                creationIdempotencyKey = normalizedIdempotencyKey,
            ),
        )
        val participation = Participation(
                user = organizer,
                groupBuy = room,
                quantity = request.organizerQuantity,
                productAmount = product.unitPrice * request.organizerQuantity,
                feeAmount = 0,
                totalAmount = product.unitPrice * request.organizerQuantity,
        )
        participationRepository.save(participation)
        val requestId = requestId()
        roomTransitionAuditService.roomCreated(room, organizer, requestId, now)
        roomTransitionAuditService.participationUpserted(room, participation, organizer, null, null, requestId, now)

        return TogetherBuyRoomCreatedResponse.from(room, now)
    }

    private fun requestId(): String = MDC.get("traceId") ?: "server-${UUID.randomUUID()}"

    private fun validateProductAndQuantity(
        product: Product,
        request: TogetherBuyRoomCreateRequest,
        roomMaxQuantity: Int,
    ) {
        if (product.store.id != request.storeId ||
            product.status != ProductStatus.ACTIVE ||
            product.store.salesStatus != StoreSalesStatus.ACTIVE
        ) {
            throw CustomException(ErrorCode.GROUPBUY_ROOM_PRODUCT_NOT_AVAILABLE)
        }
        if (request.organizerQuantity !in 1..product.maxQuantity ||
            (request.isSoloRoom && request.organizerQuantity < product.minQuantity)) {
            throw CustomException(ErrorCode.GROUPBUY_ROOM_INVALID_QUANTITY)
        }
        if (request.organizerQuantity > roomMaxQuantity) {
            throw CustomException(ErrorCode.GROUPBUY_NEW_ORGANIZER_AMOUNT_LIMIT_EXCEEDED)
        }
    }

    private fun resolveRoomMaxQuantity(product: Product, policy: OrganizerOpeningPolicy): Int {
        val maxRoomAmount = policy.maxRoomAmount ?: return product.maxQuantity
        if (product.unitPrice == 0) {
            return product.maxQuantity
        }
        val maxQuantityByAmount = maxRoomAmount / product.unitPrice
        val roomMaxQuantity = minOf(product.maxQuantity, maxQuantityByAmount)
        if (roomMaxQuantity < product.minQuantity) {
            throw CustomException(
                ErrorCode.GROUPBUY_NEW_ORGANIZER_AMOUNT_LIMIT_EXCEEDED,
                "신규 총대의 방당 모집 금액 한도는 ${maxRoomAmount}원입니다.",
            )
        }
        return roomMaxQuantity
    }

    private fun findPaymentDeadline(product: Product, request: TogetherBuyRoomCreateRequest): java.time.LocalDateTime {
        val date = storePickupPolicyService
            .getAvailability(product.store.id, request.pickupDate, request.pickupDate)
            .dates
            .single()
        val isSelectedSlot = date.selectable && date.slots.any {
            it.selectable &&
                it.startTime == request.pickupSlotStart &&
                it.endTime == request.pickupSlotEnd
        }
        if (!isSelectedSlot) {
            throw CustomException(ErrorCode.GROUPBUY_ROOM_PICKUP_NOT_AVAILABLE)
        }
        return requireNotNull(date.paymentDeadline)
    }
}
