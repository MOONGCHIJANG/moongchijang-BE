package com.moongchijang.domain.groupbuy.application

import com.moongchijang.domain.groupbuy.application.dto.TogetherBuyRoomCreateRequest
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicy
import com.moongchijang.domain.organizer.application.OrganizerOpeningPolicyService
import com.moongchijang.domain.organizer.application.OrganizerRegistrationService
import com.moongchijang.domain.organizer.application.OrganizerRiskHoldService
import com.moongchijang.domain.organizer.application.dto.OrganizerRegistrationStatusResponse
import com.moongchijang.domain.participation.domain.entity.Participation
import com.moongchijang.domain.participation.domain.repository.ParticipationRepository
import com.moongchijang.domain.product.domain.entity.Product
import com.moongchijang.domain.product.domain.entity.ProductStatus
import com.moongchijang.domain.product.domain.entity.ProductStorageType
import com.moongchijang.domain.product.domain.repository.ProductRepository
import com.moongchijang.domain.store.application.StorePickupPolicyService
import com.moongchijang.domain.store.application.dto.StorePickupAvailabilityResponse
import com.moongchijang.domain.store.application.dto.StorePickupDateAvailabilityResponse
import com.moongchijang.domain.store.application.dto.StorePickupSlotAvailabilityResponse
import com.moongchijang.domain.store.domain.entity.DistrictType
import com.moongchijang.domain.store.domain.entity.RegionType
import com.moongchijang.domain.store.domain.entity.Store
import com.moongchijang.domain.user.domain.repository.UserRepository
import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import com.moongchijang.support.UserFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

class TogetherBuyRoomCommandServiceTest {
    private val groupBuyRepository: GroupBuyRepository = mock(GroupBuyRepository::class.java)
    private val participationRepository: ParticipationRepository = mock(ParticipationRepository::class.java)
    private val productRepository: ProductRepository = mock(ProductRepository::class.java)
    private val userRepository: UserRepository = mock(UserRepository::class.java)
    private val organizerRegistrationService: OrganizerRegistrationService = mock(OrganizerRegistrationService::class.java)
    private val organizerOpeningPolicyService: OrganizerOpeningPolicyService = mock(OrganizerOpeningPolicyService::class.java)
    private val organizerRiskHoldService: OrganizerRiskHoldService = mock(OrganizerRiskHoldService::class.java)
    private val pickupPolicyService: StorePickupPolicyService = mock(StorePickupPolicyService::class.java)
    private val roomTransitionAuditService: RoomTransitionAuditService = mock(RoomTransitionAuditService::class.java)
    private val clock = Clock.fixed(Instant.parse("2026-06-01T01:00:00Z"), ZoneOffset.UTC)
    private val service = TogetherBuyRoomCommandService(
        groupBuyRepository = groupBuyRepository,
        participationRepository = participationRepository,
        productRepository = productRepository,
        userRepository = userRepository,
        organizerRegistrationService = organizerRegistrationService,
        organizerOpeningPolicyService = organizerOpeningPolicyService,
        organizerRiskHoldService = organizerRiskHoldService,
        storePickupPolicyService = pickupPolicyService,
        roomTransitionAuditService = roomTransitionAuditService,
        clock = clock,
    )

    @BeforeEach
    fun setUp() {
        `when`(organizerRegistrationService.getStatus(anyLong())).thenReturn(eligibleRegistration())
        `when`(organizerOpeningPolicyService.getPolicy(anyLong())).thenReturn(defaultPolicy())
    }

    @Test
    fun `총대 참여와 상품 스냅샷을 포함해 함께 사기 방을 생성한다`() {
        val product = product()
        val organizer = UserFixture.createKakaoUser()
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(organizer.id!!)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(product.id)).thenReturn(product)
        `when`(pickupPolicyService.getAvailability(product.store.id, PICKUP_DATE, PICKUP_DATE)).thenReturn(availability())
        `when`(groupBuyRepository.save(any(GroupBuy::class.java))).thenAnswer { invocation ->
            (invocation.arguments[0] as GroupBuy).apply { id = 55L }
        }

        val result = service.create(organizer.id!!, request())

        assertThat(result.groupBuyId).isEqualTo(55L)
        assertThat(result.status.name).isEqualTo("RECRUITING")
        assertThat(result.progress.totalQuantity).isEqualTo(2)
        assertThat(result.paymentDeadline).isEqualTo(PAYMENT_DEADLINE)
        val roomCaptor = ArgumentCaptor.forClass(GroupBuy::class.java)
        verify(groupBuyRepository).save(roomCaptor.capture())
        assertThat(roomCaptor.value.status).isEqualTo(GroupBuyStatus.IN_PROGRESS)
        assertThat(roomCaptor.value.product).isSameAs(product)
        assertThat(roomCaptor.value.organizer).isSameAs(organizer)
        assertThat(roomCaptor.value.price).isEqualTo(product.unitPrice)
        val participationCaptor = ArgumentCaptor.forClass(Participation::class.java)
        verify(participationRepository).save(participationCaptor.capture())
        assertThat(participationCaptor.value.user).isSameAs(organizer)
        assertThat(participationCaptor.value.quantity).isEqualTo(2)
        assertThat(participationCaptor.value.totalAmount).isEqualTo(12_000)
    }

    @Test
    fun `같은 멱등 키로 방 생성을 재시도하면 기존 방만 반환한다`() {
        val product = product()
        val organizer = UserFixture.createKakaoUser(id = 1L)
        var createdRoom: GroupBuy? = null
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(organizer.id!!)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(product.id)).thenReturn(product)
        `when`(pickupPolicyService.getAvailability(product.store.id, PICKUP_DATE, PICKUP_DATE)).thenReturn(availability())
        `when`(groupBuyRepository.findByOrganizer_IdAndCreationIdempotencyKey(organizer.id!!, "create-42"))
            .thenAnswer { createdRoom }
        `when`(groupBuyRepository.save(any(GroupBuy::class.java))).thenAnswer { invocation ->
            (invocation.arguments[0] as GroupBuy).apply {
                id = 55L
                createdRoom = this
            }
        }

        val first = service.create(organizer.id!!, request(), "create-42")
        val retried = service.create(organizer.id!!, request(), "create-42")

        assertThat(retried.groupBuyId).isEqualTo(first.groupBuyId)
        verify(groupBuyRepository, times(1)).save(any(GroupBuy::class.java))
        verify(participationRepository, times(1)).save(any(Participation::class.java))
    }

    @Test
    fun `멱등 키가 최대 길이를 넘으면 방을 만들 수 없다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(organizer.id!!)).thenReturn(organizer)

        val exception = assertThrows<CustomException> {
            service.create(organizer.id!!, request(), "a".repeat(101))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }

    @Test
    fun `상품이 요청 매장에 속하지 않으면 방을 만들 수 없다`() {
        val product = product()
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(UserFixture.createKakaoUser())
        `when`(productRepository.findWithStoreById(product.id)).thenReturn(product)

        val exception = assertThrows<CustomException> {
            service.create(1L, request(storeId = 999L))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ROOM_PRODUCT_NOT_AVAILABLE)
    }

    @Test
    fun `선택한 픽업 시간대가 더 이상 가능하지 않으면 방을 만들 수 없다`() {
        val product = product()
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(UserFixture.createKakaoUser())
        `when`(productRepository.findWithStoreById(product.id)).thenReturn(product)
        `when`(pickupPolicyService.getAvailability(product.store.id, PICKUP_DATE, PICKUP_DATE)).thenReturn(
            availability(slotSelectable = false),
        )

        val exception = assertThrows<CustomException> {
            service.create(1L, request())
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ROOM_PICKUP_NOT_AVAILABLE)
    }

    @Test
    fun `단독 구매 방은 총대 수량만으로 최소 수량을 만족해야 한다`() {
        val product = product()
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(UserFixture.createKakaoUser())
        `when`(productRepository.findWithStoreById(product.id)).thenReturn(product)

        val exception = assertThrows<CustomException> {
            service.create(1L, request(organizerQuantity = 2, isSoloRoom = true))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ROOM_INVALID_QUANTITY)
    }

    @Test
    fun `재판매 금지 미동의면 방을 만들 수 없다`() {
        val exception = assertThrows<CustomException> {
            service.create(1L, request(resaleProhibitionAgreed = false))
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }

    @Test
    fun `총대 등록이 완료되지 않으면 방을 만들 수 없다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(20L)).thenReturn(product())
        `when`(organizerRegistrationService.getStatus(1L)).thenReturn(eligibleRegistration(canOpenTogetherRoom = false))

        val exception = assertThrows<CustomException> { service.create(1L, request()) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ORGANIZER_REGISTRATION_INCOMPLETE)
    }

    @Test
    fun `동시 진행 방 한도를 초과하면 방을 만들 수 없다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(20L)).thenReturn(product())
        `when`(organizerOpeningPolicyService.getPolicy(1L)).thenReturn(defaultPolicy(activeRoomCount = 5))

        val exception = assertThrows<CustomException> { service.create(1L, request()) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_ORGANIZER_ACTIVE_ROOM_LIMIT_EXCEEDED)
    }

    @Test
    fun `신규 총대 방은 금액 한도에 맞춘 최대 수량으로 생성된다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        val expensiveProduct = product(unitPrice = 100_000, minQuantity = 2, maxQuantity = 10)
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(20L)).thenReturn(expensiveProduct)
        `when`(pickupPolicyService.getAvailability(expensiveProduct.store.id, PICKUP_DATE, PICKUP_DATE)).thenReturn(availability())
        `when`(groupBuyRepository.save(any(GroupBuy::class.java))).thenAnswer { it.arguments[0] as GroupBuy }

        service.create(1L, request(organizerQuantity = 2))

        val captor = ArgumentCaptor.forClass(GroupBuy::class.java)
        verify(groupBuyRepository).save(captor.capture())
        assertThat(captor.value.maxQuantity).isEqualTo(5)
    }

    @Test
    fun `상품 수량은 유효하지만 신규 총대 금액 한도를 넘으면 한도 초과 오류를 반환한다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        val expensiveProduct = product(unitPrice = 100_000, minQuantity = 2, maxQuantity = 10)
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(20L)).thenReturn(expensiveProduct)

        val exception = assertThrows<CustomException> { service.create(1L, request(organizerQuantity = 6)) }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.GROUPBUY_NEW_ORGANIZER_AMOUNT_LIMIT_EXCEEDED)
    }

    @Test
    fun `무료 상품은 금액 한도 계산 없이 상품 최대 수량으로 방을 생성한다`() {
        val organizer = UserFixture.createKakaoUser(id = 1L)
        val freeProduct = product(unitPrice = 0, minQuantity = 1, maxQuantity = 10)
        `when`(userRepository.findWithLockByIdAndDeletedAtIsNull(1L)).thenReturn(organizer)
        `when`(productRepository.findWithStoreById(20L)).thenReturn(freeProduct)
        `when`(pickupPolicyService.getAvailability(freeProduct.store.id, PICKUP_DATE, PICKUP_DATE)).thenReturn(availability())
        `when`(groupBuyRepository.save(any(GroupBuy::class.java))).thenAnswer { it.arguments[0] as GroupBuy }

        service.create(1L, request(organizerQuantity = 10))

        val captor = ArgumentCaptor.forClass(GroupBuy::class.java)
        verify(groupBuyRepository).save(captor.capture())
        assertThat(captor.value.maxQuantity).isEqualTo(10)
    }

    private fun request(
        storeId: Long = 10L,
        organizerQuantity: Int = 2,
        isSoloRoom: Boolean = false,
        resaleProhibitionAgreed: Boolean = true,
    ) = TogetherBuyRoomCreateRequest(
        storeId = storeId,
        storeProductId = 20L,
        pickupDate = PICKUP_DATE,
        pickupSlotStart = LocalTime.of(14, 0),
        pickupSlotEnd = LocalTime.of(15, 0),
        organizerQuantity = organizerQuantity,
        resaleProhibitionAgreed = resaleProhibitionAgreed,
        isSoloRoom = isSoloRoom,
    )

    private fun product(
        unitPrice: Int = 6_000,
        minQuantity: Int = 5,
        maxQuantity: Int = 20,
    ) = Product(
        store = Store(
            name = "테스트 매장",
            address = "서울 성동구",
            region = RegionType.SEOUL,
            district = DistrictType.SEOUL_ALL,
        ).also { it.id = 10L },
        name = "테스트 상품",
        description = "테스트 설명",
        unitPrice = unitPrice,
        minQuantity = minQuantity,
        maxQuantity = maxQuantity,
        preparationDays = 2,
        storageType = ProductStorageType.ROOM_TEMPERATURE,
        status = ProductStatus.ACTIVE,
        thumbnailKey = "products/test.jpg",
    ).also { it.id = 20L }

    private fun availability(slotSelectable: Boolean = true) = StorePickupAvailabilityResponse(
        storeId = 10L,
        preparationDays = 2,
        maxAdvanceDays = 14,
        dates = listOf(
            StorePickupDateAvailabilityResponse(
                date = PICKUP_DATE,
                selectable = slotSelectable,
                unavailableReason = null,
                paymentDeadline = if (slotSelectable) PAYMENT_DEADLINE else null,
                sameDayPaymentWarning = false,
                slots = listOf(
                    StorePickupSlotAvailabilityResponse(
                        startTime = LocalTime.of(14, 0),
                        endTime = LocalTime.of(15, 0),
                        selectable = slotSelectable,
                        unavailableReason = null,
                        remainingQuantity = null,
                    ),
                ),
            ),
        ),
    )

    private fun eligibleRegistration(canOpenTogetherRoom: Boolean = true) = OrganizerRegistrationStatusResponse(
        identityVerified = true,
        accountHolderVerified = true,
        personalUseAgreed = true,
        noAdditionalFeeAgreed = true,
        settlementAccountDisclosureAgreed = true,
        canOpenTogetherRoom = canOpenTogetherRoom,
        settlementAccount = null,
    )

    private fun defaultPolicy(activeRoomCount: Int = 0) = OrganizerOpeningPolicy(
        completedRoomCount = 0,
        activeRoomCount = activeRoomCount,
        maxConcurrentRooms = 5,
        maxParticipants = 10,
        maxRoomAmount = 500_000,
    )

    companion object {
        private val PICKUP_DATE = LocalDate.of(2026, 6, 5)
        private val PAYMENT_DEADLINE = LocalDateTime.of(2026, 6, 3, 23, 59)
    }
}
