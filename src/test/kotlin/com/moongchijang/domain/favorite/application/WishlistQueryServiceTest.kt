package com.moongchijang.domain.favorite.application

import com.moongchijang.domain.favorite.application.dto.WishSortType
import com.moongchijang.domain.favorite.application.dto.WishlistTargetType
import com.moongchijang.domain.favorite.domain.entity.Favorite
import com.moongchijang.domain.favorite.domain.repository.FavoriteRepository
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.product.domain.entity.Product
import com.moongchijang.domain.product.domain.entity.ProductStorageType
import com.moongchijang.domain.store.domain.entity.DistrictType
import com.moongchijang.domain.store.domain.entity.RegionType
import com.moongchijang.domain.store.domain.entity.Store
import com.moongchijang.global.util.S3ImageReferenceResolver
import com.moongchijang.support.GroupBuyFixture
import com.moongchijang.support.UserFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.verify
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@ExtendWith(MockitoExtension::class)
class WishlistQueryServiceTest {

    @Mock
    private lateinit var favoriteRepository: FavoriteRepository

    @Mock
    private lateinit var groupBuyRepository: GroupBuyRepository

    @Mock
    private lateinit var s3ImageReferenceResolver: S3ImageReferenceResolver

    private val clock: Clock = Clock.fixed(Instant.parse("2026-05-22T01:00:00Z"), ZoneOffset.UTC)
    private val service by lazy {
        WishlistQueryService(favoriteRepository, groupBuyRepository, s3ImageReferenceResolver, clock)
    }

    @Test
    fun `상품 찜 목록은 상품 카드 정보와 픽업 시작일을 반환한다`() {
        val userId = 1L
        val pageable = PageRequest.of(0, 20)
        val product = product(id = 101L, preparationDays = 3)
        val favorite = Favorite(user = UserFixture.createKakaoUser(id = userId), product = product)
        `when`(favoriteRepository.findWishlistFavorites(userId, WishSortType.LATEST, pageable))
            .thenReturn(PageImpl(listOf(favorite), pageable, 1))
        `when`(s3ImageReferenceResolver.resolveForRead(product.thumbnailKey)).thenReturn("https://cdn.example.com/product.jpg")

        val result = service.getWishlist(userId, WishSortType.LATEST, pageable)
        val card = result.content.single()

        verify(favoriteRepository).findWishlistFavorites(userId, WishSortType.LATEST, pageable)
        verify(groupBuyRepository).countByProductIdInAndStatusIn(
            listOf(product.id),
            setOf(
                com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus.IN_PROGRESS,
                com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus.ACHIEVED,
            ),
        )
        assertEquals(101L, card.productId)
        assertEquals(WishlistTargetType.PRODUCT, card.targetType)
        assertEquals(null, card.groupBuyId)
        assertEquals("https://cdn.example.com/product.jpg", card.thumbnailUrl)
        assertEquals("상품 찜 테스트 매장", card.storeName)
        assertEquals("서울", card.regionLabel)
        assertEquals("상품 101", card.productName)
        assertEquals(3_000, card.unitPrice)
        assertEquals(2, card.minQuantity)
        assertEquals(LocalDate.of(2026, 5, 25), card.pickupAvailableFrom)
        assertEquals(0, card.activeTogetherRoomCount)
    }

    @Test
    fun `인기순과 가격순은 저장소 정렬 조건으로 전달한다`() {
        val userId = 2L
        val pageable = PageRequest.of(0, 10)
        `when`(favoriteRepository.findWishlistFavorites(userId, WishSortType.POPULAR, pageable))
            .thenReturn(PageImpl(emptyList(), pageable, 0))
        `when`(favoriteRepository.findWishlistFavorites(userId, WishSortType.PRICE_ASC, pageable))
            .thenReturn(PageImpl(emptyList(), pageable, 0))

        service.getWishlist(userId, WishSortType.POPULAR, pageable)
        service.getWishlist(userId, WishSortType.PRICE_ASC, pageable)

        verify(favoriteRepository).findWishlistFavorites(userId, WishSortType.POPULAR, pageable)
        verify(favoriteRepository).findWishlistFavorites(userId, WishSortType.PRICE_ASC, pageable)
    }

    @Test
    fun `상품 연결이 없는 기존 공구 찜도 레거시 카드로 반환한다`() {
        val userId = 3L
        val pageable = PageRequest.of(0, 10)
        val groupBuy = GroupBuyFixture.createGroupBuy(
            id = 301L,
            status = GroupBuyStatus.IN_PROGRESS,
            price = 8_000,
        ).apply {
            productName = "기존 공구 상품"
            minQuantity = 3
            thumbnailKey = "group-buys/legacy.jpg"
        }
        val favorite = Favorite(user = UserFixture.createKakaoUser(id = userId), groupBuy = groupBuy)
        `when`(favoriteRepository.findWishlistFavorites(userId, WishSortType.LATEST, pageable))
            .thenReturn(PageImpl(listOf(favorite), pageable, 1))

        val card = service.getWishlist(userId, WishSortType.LATEST, pageable).content.single()

        assertEquals(WishlistTargetType.LEGACY_GROUP_BUY, card.targetType)
        assertEquals(null, card.productId)
        assertEquals(301L, card.groupBuyId)
        assertEquals("기존 공구 상품", card.productName)
        assertEquals(8_000, card.unitPrice)
        assertEquals(3, card.minQuantity)
        assertEquals(1, card.activeTogetherRoomCount)
    }

    private fun product(id: Long, preparationDays: Int) = Product(
        store = Store(
            name = "상품 찜 테스트 매장",
            address = "서울 강남구",
            region = RegionType.SEOUL,
            district = DistrictType.SEOUL_GANGNAM_YEOKSAM_SAMSEONG,
            id = 10L,
        ),
        name = "상품 $id",
        description = "상품 설명",
        unitPrice = 3_000,
        minQuantity = 2,
        maxQuantity = 100,
        preparationDays = preparationDays,
        storageType = ProductStorageType.ROOM_TEMPERATURE,
        thumbnailKey = "products/thumbnail.jpg",
        id = id,
    )
}
